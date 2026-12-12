package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class BillingCalculator {

    public static final BigDecimal VAT_RATE = new BigDecimal("0.19");
    public static final BigDecimal ONE_PLUS_VAT = new BigDecimal("1.19");
    public static final BigDecimal CO2_KG_PER_KWH = new BigDecimal("0.42");
    public static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final BigDecimal ZERO_2 = new BigDecimal("0.00");
    public static final BigDecimal ZERO_1 = new BigDecimal("0.0");

    public static final String ENERGY_LINE_DESCRIPTION = "Arbeitspreis Mieterstrom Solar";
    public static final String BASE_LINE_DESCRIPTION = "Grundpreis";

    private BillingCalculator() {}

    public static PeriodAggregate calculateDay(DayConsumption day, TariffRate tariff) {
        BigDecimal energyNet = round2(day.consumptionKwh().multiply(tariff.energyPriceNet()));
        BigDecimal energyGross = round2(energyNet.multiply(tariff.vatMultiplier()));

        BigDecimal refEnergyNet = round2(day.consumptionKwh().multiply(tariff.referenceEnergyPriceNet()));
        BigDecimal counterfactualGross = round2(refEnergyNet.multiply(tariff.vatMultiplier()));
        BigDecimal savingsGross = counterfactualGross.subtract(energyGross);

        return new PeriodAggregate(
                day.date(),
                day.date(),
                1,
                true,
                false,
                false,
                false,
                scale2(day.consumptionKwh()),
                scale2(day.pvKwh()),
                scale2(day.gridKwh()),
                pvSharePercent(day.pvKwh(), day.consumptionKwh()),
                energyGross,
                ZERO_2,
                energyGross,
                counterfactualGross,
                savingsGross,
                effectivePriceGrossCt(energyGross, day.consumptionKwh()),
                co2Kg(day.pvKwh()),
                null,
                null);
    }

    public static MonthlyBillingResult calculateMonth(
            YearMonth month,
            List<DayConsumption> days,
            List<TariffRate> tariffs,
            @Nullable LocalDate invoiceExpectedOn) {
        if (days.isEmpty()) {
            PeriodAggregate empty = new PeriodAggregate(
                    month.atDay(1),
                    month.atDay(1),
                    0,
                    false,
                    false,
                    true,
                    true,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_1,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_2,
                    ZERO_1,
                    null,
                    invoiceExpectedOn);
            return new MonthlyBillingResult(month, empty, ZERO_2, ZERO_2, ZERO_2, ZERO_2, ZERO_2, ZERO_2, List.of());
        }

        List<DayConsumption> ordered =
                days.stream().sorted(Comparator.comparing(DayConsumption::date)).toList();

        int daysInMonth = month.lengthOfMonth();
        int daysAvailable = ordered.size();
        boolean complete = daysAvailable == daysInMonth;
        boolean provisional = !complete;

        List<TariffSegment> segments = partitionByTariff(ordered, tariffs);
        BigDecimal vatRate = segments.getFirst().tariff().vatRate();

        BigDecimal totalConsumption = ZERO_2;
        BigDecimal totalPv = ZERO_2;
        BigDecimal totalGrid = ZERO_2;

        BigDecimal totalEnergyNet = ZERO_2;
        BigDecimal totalBaseNet = ZERO_2;
        BigDecimal totalRefEnergyNet = ZERO_2;
        BigDecimal totalRefBaseNet = ZERO_2;

        List<CalculatedInvoiceLine> energyLines = new ArrayList<>();
        List<CalculatedInvoiceLine> baseLines = new ArrayList<>();

        boolean singleFullSegment = complete && segments.size() == 1;

        for (TariffSegment segment : segments) {
            TariffRate tariff = segment.tariff();
            BigDecimal segKwh = segment.consumptionKwh();

            totalConsumption = totalConsumption.add(segKwh);
            totalPv = totalPv.add(segment.pvKwh());
            totalGrid = totalGrid.add(segment.gridKwh());

            BigDecimal segEnergyNet = round2(segKwh.multiply(tariff.energyPriceNet()));
            BigDecimal segBaseNet = singleFullSegment
                    ? scale2(tariff.basePriceNet())
                    : proRateBase(tariff.basePriceNet(), segment.days(), daysInMonth);

            BigDecimal segRefEnergyNet = round2(segKwh.multiply(tariff.referenceEnergyPriceNet()));
            BigDecimal segRefBaseNet = singleFullSegment
                    ? scale2(tariff.referenceBasePriceNet())
                    : proRateBase(tariff.referenceBasePriceNet(), segment.days(), daysInMonth);

            totalEnergyNet = totalEnergyNet.add(segEnergyNet);
            totalBaseNet = totalBaseNet.add(segBaseNet);
            totalRefEnergyNet = totalRefEnergyNet.add(segRefEnergyNet);
            totalRefBaseNet = totalRefBaseNet.add(segRefBaseNet);

            energyLines.add(new CalculatedInvoiceLine(
                    0,
                    InvoiceLineType.ENERGY,
                    ENERGY_LINE_DESCRIPTION,
                    segment.periodStart(),
                    segment.periodEnd(),
                    scale2(segKwh),
                    "kWh",
                    tariff.energyPriceNet().setScale(6, RoundingMode.HALF_UP),
                    segEnergyNet));

            BigDecimal baseQuantity = singleFullSegment
                    ? new BigDecimal("1.00")
                    : BigDecimal.valueOf(segment.days())
                            .divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP);
            baseLines.add(new CalculatedInvoiceLine(
                    0,
                    InvoiceLineType.BASE,
                    BASE_LINE_DESCRIPTION,
                    segment.periodStart(),
                    segment.periodEnd(),
                    baseQuantity,
                    "Monat",
                    tariff.basePriceNet().setScale(6, RoundingMode.HALF_UP),
                    segBaseNet));
        }

        BigDecimal netAmount = totalEnergyNet.add(totalBaseNet);
        BigDecimal vatAmount = round2(netAmount.multiply(vatRate));
        BigDecimal grossAmount = netAmount.add(vatAmount);

        BigDecimal refNet = totalRefEnergyNet.add(totalRefBaseNet);
        BigDecimal refVat = round2(refNet.multiply(vatRate));
        BigDecimal counterfactualGross = refNet.add(refVat);
        BigDecimal savingsGross = counterfactualGross.subtract(grossAmount);

        BigDecimal onePlusVat = BigDecimal.ONE.add(vatRate);
        BigDecimal energyCostGross = round2(totalEnergyNet.multiply(onePlusVat));
        BigDecimal baseCostGross = round2(totalBaseNet.multiply(onePlusVat));

        List<CalculatedInvoiceLine> numberedLines = new ArrayList<>(energyLines.size() + baseLines.size());
        int pos = 1;
        for (CalculatedInvoiceLine line : energyLines) {
            numberedLines.add(withPosition(line, pos++));
        }
        for (CalculatedInvoiceLine line : baseLines) {
            numberedLines.add(withPosition(line, pos++));
        }

        PeriodAggregate aggregate = new PeriodAggregate(
                ordered.getFirst().date(),
                ordered.getLast().date(),
                daysAvailable,
                complete,
                false,
                provisional,
                true,
                scale2(totalConsumption),
                scale2(totalPv),
                scale2(totalGrid),
                pvSharePercent(totalPv, totalConsumption),
                energyCostGross,
                baseCostGross,
                grossAmount,
                counterfactualGross,
                savingsGross,
                effectivePriceGrossCt(grossAmount, totalConsumption),
                co2Kg(totalPv),
                null,
                invoiceExpectedOn);

        return new MonthlyBillingResult(
                month,
                aggregate,
                totalEnergyNet,
                totalBaseNet,
                netAmount,
                vatAmount,
                grossAmount,
                counterfactualGross,
                List.copyOf(numberedLines));
    }

    public static PeriodAggregate aggregateFromStoredInvoice(
            String invoiceNumber,
            LocalDate periodStart,
            LocalDate periodEnd,
            BigDecimal consumptionKwh,
            BigDecimal pvKwh,
            BigDecimal gridKwh,
            BigDecimal energyNet,
            BigDecimal baseNet,
            BigDecimal grossAmount,
            BigDecimal counterfactualGross) {
        int days = (int) (periodEnd.toEpochDay() - periodStart.toEpochDay() + 1);
        BigDecimal energyCostGross = round2(energyNet.multiply(ONE_PLUS_VAT));
        BigDecimal baseCostGross = round2(baseNet.multiply(ONE_PLUS_VAT));
        BigDecimal savingsGross = counterfactualGross.subtract(grossAmount);

        return new PeriodAggregate(
                periodStart,
                periodEnd,
                days,
                true,
                true,
                false,
                true,
                scale2(consumptionKwh),
                scale2(pvKwh),
                scale2(gridKwh),
                pvSharePercent(pvKwh, consumptionKwh),
                energyCostGross,
                baseCostGross,
                scale2(grossAmount),
                scale2(counterfactualGross),
                scale2(savingsGross),
                effectivePriceGrossCt(grossAmount, consumptionKwh),
                co2Kg(pvKwh),
                invoiceNumber,
                null);
    }

    public static PeriodAggregate aggregateYear(int year, List<PeriodAggregate> monthAggregates) {
        if (monthAggregates.isEmpty()) {
            throw new IllegalArgumentException("Year " + year + " requires at least one month aggregate.");
        }
        int totalDays = 0;
        BigDecimal consumption = ZERO_2;
        BigDecimal pv = ZERO_2;
        BigDecimal grid = ZERO_2;
        BigDecimal energyCostGross = ZERO_2;
        BigDecimal baseCostGross = ZERO_2;
        BigDecimal totalCostGross = ZERO_2;
        BigDecimal counterfactualGross = ZERO_2;
        BigDecimal savingsGross = ZERO_2;

        boolean allComplete = monthAggregates.size() == 12;
        boolean allInvoiced = monthAggregates.size() == 12;

        for (PeriodAggregate m : monthAggregates) {
            totalDays += m.days();
            consumption = consumption.add(m.consumptionKwh());
            pv = pv.add(m.pvKwh());
            grid = grid.add(m.gridKwh());
            energyCostGross = energyCostGross.add(m.energyCostGross());
            baseCostGross = baseCostGross.add(m.baseCostGross());
            totalCostGross = totalCostGross.add(m.totalCostGross());
            counterfactualGross = counterfactualGross.add(m.counterfactualGross());
            savingsGross = savingsGross.add(m.savingsGross());
            allComplete = allComplete && m.complete();
            allInvoiced = allInvoiced && m.invoiced();
        }

        return new PeriodAggregate(
                monthAggregates.getFirst().from(),
                monthAggregates.getLast().to(),
                totalDays,
                allComplete,
                allInvoiced,
                !allComplete,
                true,
                scale2(consumption),
                scale2(pv),
                scale2(grid),
                pvSharePercent(pv, consumption),
                scale2(energyCostGross),
                scale2(baseCostGross),
                scale2(totalCostGross),
                scale2(counterfactualGross),
                scale2(savingsGross),
                effectivePriceGrossCt(totalCostGross, consumption),
                co2Kg(pv),
                null,
                null);
    }

    public static TariffRate resolveTariffForDate(LocalDate date, List<TariffRate> tariffs) {
        return tariffs.stream()
                .filter(t -> t.appliesOn(date))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No tariff applies on " + date));
    }

    public static BigDecimal pvSharePercent(BigDecimal pvKwh, BigDecimal consumptionKwh) {
        if (consumptionKwh.signum() == 0) {
            return ZERO_1;
        }
        return pvKwh.multiply(HUNDRED).divide(consumptionKwh, 1, RoundingMode.HALF_UP);
    }

    public static BigDecimal co2Kg(BigDecimal pvKwh) {
        return pvKwh.multiply(CO2_KG_PER_KWH).setScale(1, RoundingMode.HALF_UP);
    }

    public static BigDecimal effectivePriceGrossCt(BigDecimal grossEur, BigDecimal consumptionKwh) {
        if (consumptionKwh.signum() == 0) {
            return ZERO_2;
        }
        return grossEur.multiply(HUNDRED).divide(consumptionKwh, 2, RoundingMode.HALF_UP);
    }

    public static @Nullable BigDecimal percentDelta(@Nullable BigDecimal current, @Nullable BigDecimal prior) {
        if (current == null || prior == null || prior.signum() == 0) {
            return null;
        }
        return current.subtract(prior).multiply(HUNDRED).divide(prior, 1, RoundingMode.HALF_UP);
    }

    public static @Nullable BigDecimal dailyAverageDeltaPercent(
            BigDecimal currentKwh, int currentDays, BigDecimal previousKwh, int previousDays) {
        if (currentDays <= 0 || previousDays <= 0 || previousKwh.signum() == 0) {
            return null;
        }
        BigDecimal numerator = currentKwh.multiply(BigDecimal.valueOf(previousDays));
        BigDecimal denominator = previousKwh.multiply(BigDecimal.valueOf(currentDays));
        return numerator.subtract(denominator).multiply(HUNDRED).divide(denominator, 1, RoundingMode.HALF_UP);
    }

    public static BigDecimal round2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal proRateBase(BigDecimal monthlyBaseNet, int days, int daysInMonth) {
        return monthlyBaseNet
                .multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP);
    }

    private static List<TariffSegment> partitionByTariff(List<DayConsumption> orderedDays, List<TariffRate> tariffs) {
        List<TariffSegment> segments = new ArrayList<>();
        TariffRate currentTariff = null;
        LocalDate segStart = null;
        LocalDate segEnd = null;
        int segDays = 0;
        BigDecimal segKwh = ZERO_2;
        BigDecimal segPv = ZERO_2;
        BigDecimal segGrid = ZERO_2;

        for (DayConsumption day : orderedDays) {
            TariffRate dayTariff = resolveTariffForDate(day.date(), tariffs);
            if (currentTariff == null) {
                currentTariff = dayTariff;
                segStart = day.date();
                segEnd = day.date();
                segDays = 1;
                segKwh = day.consumptionKwh();
                segPv = day.pvKwh();
                segGrid = day.gridKwh();
            } else if (currentTariff.id().equals(dayTariff.id())) {
                segEnd = day.date();
                segDays++;
                segKwh = segKwh.add(day.consumptionKwh());
                segPv = segPv.add(day.pvKwh());
                segGrid = segGrid.add(day.gridKwh());
            } else {
                segments.add(new TariffSegment(currentTariff, segStart, segEnd, segDays, segKwh, segPv, segGrid));
                currentTariff = dayTariff;
                segStart = day.date();
                segEnd = day.date();
                segDays = 1;
                segKwh = day.consumptionKwh();
                segPv = day.pvKwh();
                segGrid = day.gridKwh();
            }
        }
        if (currentTariff != null) {
            segments.add(new TariffSegment(currentTariff, segStart, segEnd, segDays, segKwh, segPv, segGrid));
        }
        return segments;
    }

    private static CalculatedInvoiceLine withPosition(CalculatedInvoiceLine line, int position) {
        return new CalculatedInvoiceLine(
                position,
                line.lineType(),
                line.description(),
                line.periodStart(),
                line.periodEnd(),
                line.quantity(),
                line.unit(),
                line.unitPriceNet(),
                line.netAmount());
    }

    private record TariffSegment(
            TariffRate tariff,
            LocalDate periodStart,
            LocalDate periodEnd,
            int days,
            BigDecimal consumptionKwh,
            BigDecimal pvKwh,
            BigDecimal gridKwh) {}
}
