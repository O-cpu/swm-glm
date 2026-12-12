package com.muster.mieterstrom.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.muster.mieterstrom.billing.domain.BillingCalculator;
import com.muster.mieterstrom.billing.domain.DayConsumption;
import com.muster.mieterstrom.billing.domain.InvoiceLineType;
import com.muster.mieterstrom.billing.domain.InvoiceStatus;
import com.muster.mieterstrom.billing.domain.InvoiceStatusResolver;
import com.muster.mieterstrom.billing.domain.MonthlyBillingResult;
import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import com.muster.mieterstrom.billing.domain.TariffRate;
import com.muster.mieterstrom.billing.domain.TariffValidator;
import com.muster.mieterstrom.billing.pdf.InvoicePdfRenderer;
import com.muster.mieterstrom.metering.domain.DailyReadingGenerator;
import com.muster.mieterstrom.metering.domain.GeneratedDay;
import com.muster.mieterstrom.metering.domain.YearVacations;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BillingDomainTest {

    private static final TariffRate TARIFF_2025 = new TariffRate(
            UUID.fromString("00000000-0000-4000-8000-000000000011"),
            "Mieterstrom Solar",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 12, 31),
            new BigDecimal("0.270000"),
            new BigDecimal("9.00"),
            "Grundversorgung (Vergleichstarif)",
            new BigDecimal("0.300000"),
            new BigDecimal("10.00"),
            new BigDecimal("0.19"));

    private static final TariffRate TARIFF_2026 = new TariffRate(
            UUID.fromString("00000000-0000-4000-8000-000000000012"),
            "Mieterstrom Solar",
            LocalDate.of(2026, 1, 1),
            null,
            new BigDecimal("0.288000"),
            new BigDecimal("9.45"),
            "Grundversorgung (Vergleichstarif)",
            new BigDecimal("0.320000"),
            new BigDecimal("10.50"),
            new BigDecimal("0.19"));

    private static final List<TariffRate> SEED_TARIFFS = List.of(TARIFF_2025, TARIFF_2026);

    @Test
    void tariffGrossDisplayValuesMatchSection63() {
        assertThat(TARIFF_2025.energyPriceGrossCt()).isEqualByComparingTo("32.13");
        assertThat(TARIFF_2025.basePriceGrossEur()).isEqualByComparingTo("10.71");
        assertThat(TARIFF_2025.referenceEnergyPriceGrossCt()).isEqualByComparingTo("35.70");
        assertThat(TARIFF_2025.referenceBasePriceGrossEur()).isEqualByComparingTo("11.90");

        assertThat(TARIFF_2026.energyPriceGrossCt()).isEqualByComparingTo("34.27");
        assertThat(TARIFF_2026.basePriceGrossEur()).isEqualByComparingTo("11.25");
        assertThat(TARIFF_2026.referenceEnergyPriceGrossCt()).isEqualByComparingTo("38.08");
        assertThat(TARIFF_2026.referenceBasePriceGrossEur()).isEqualByComparingTo("12.50");
    }

    @Test
    void tariffValidatorEnforcesAllFiveStartupInvariants() {
        TariffValidator.validate(SEED_TARIFFS);

        // 91 % energy price rejected
        TariffRate energy91 = new TariffRate(
                TARIFF_2026.id(),
                TARIFF_2026.name(),
                TARIFF_2026.validFrom(),
                null,
                new BigDecimal("0.291200"),
                TARIFF_2026.basePriceNet(),
                TARIFF_2026.referenceName(),
                TARIFF_2026.referenceEnergyPriceNet(),
                TARIFF_2026.referenceBasePriceNet(),
                TARIFF_2026.vatRate());
        assertThatThrownBy(() -> TariffValidator.validate(List.of(TARIFF_2025, energy91)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("90 %");

        // 91 % base price rejected
        TariffRate base91 = new TariffRate(
                TARIFF_2026.id(),
                TARIFF_2026.name(),
                TARIFF_2026.validFrom(),
                null,
                TARIFF_2026.energyPriceNet(),
                new BigDecimal("9.56"),
                TARIFF_2026.referenceName(),
                TARIFF_2026.referenceEnergyPriceNet(),
                TARIFF_2026.referenceBasePriceNet(),
                TARIFF_2026.vatRate());
        assertThatThrownBy(() -> TariffValidator.validate(List.of(TARIFF_2025, base91)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("90 %");

        // Gap between rows rejected
        TariffRate gapped2026 = new TariffRate(
                TARIFF_2026.id(),
                TARIFF_2026.name(),
                LocalDate.of(2026, 1, 2),
                null,
                TARIFF_2026.energyPriceNet(),
                TARIFF_2026.basePriceNet(),
                TARIFF_2026.referenceName(),
                TARIFF_2026.referenceEnergyPriceNet(),
                TARIFF_2026.referenceBasePriceNet(),
                TARIFF_2026.vatRate());
        assertThatThrownBy(() -> TariffValidator.validate(List.of(TARIFF_2025, gapped2026)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("contiguous");

        // Wrong VAT rejected
        TariffRate badVat = new TariffRate(
                TARIFF_2026.id(),
                TARIFF_2026.name(),
                TARIFF_2026.validFrom(),
                null,
                TARIFF_2026.energyPriceNet(),
                TARIFF_2026.basePriceNet(),
                TARIFF_2026.referenceName(),
                TARIFF_2026.referenceEnergyPriceNet(),
                TARIFF_2026.referenceBasePriceNet(),
                new BigDecimal("0.07"));
        assertThatThrownBy(() -> TariffValidator.validate(List.of(TARIFF_2025, badVat)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("0.19");

        // Closed final row (0 open-ended) rejected
        TariffRate closed2026 = new TariffRate(
                TARIFF_2026.id(),
                TARIFF_2026.name(),
                TARIFF_2026.validFrom(),
                LocalDate.of(2026, 12, 31),
                TARIFF_2026.energyPriceNet(),
                TARIFF_2026.basePriceNet(),
                TARIFF_2026.referenceName(),
                TARIFF_2026.referenceEnergyPriceNet(),
                TARIFF_2026.referenceBasePriceNet(),
                TARIFF_2026.vatRate());
        assertThatThrownBy(() -> TariffValidator.validate(List.of(TARIFF_2025, closed2026)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("open-ended");

        assertThatThrownBy(() -> TariffValidator.validate(List.of())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void invoiceStatusResolverMatchesAllFiveDatesForRe202611() {
        LocalDate collectionDate = LocalDate.of(2026, 12, 12);
        assertThat(InvoiceStatusResolver.resolve(collectionDate, 5, LocalDate.of(2026, 12, 2)))
                .isEqualTo(InvoiceStatus.OPEN);
        assertThat(InvoiceStatusResolver.resolve(collectionDate, 5, LocalDate.of(2026, 12, 6)))
                .isEqualTo(InvoiceStatus.OPEN);
        assertThat(InvoiceStatusResolver.resolve(collectionDate, 5, LocalDate.of(2026, 12, 7)))
                .isEqualTo(InvoiceStatus.DIRECT_DEBIT_ANNOUNCED);
        assertThat(InvoiceStatusResolver.resolve(collectionDate, 5, LocalDate.of(2026, 12, 11)))
                .isEqualTo(InvoiceStatus.DIRECT_DEBIT_ANNOUNCED);
        assertThat(InvoiceStatusResolver.resolve(collectionDate, 5, LocalDate.of(2026, 12, 12)))
                .isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void singleDay20250101MatchesWorkedExample() {
        GeneratedDay gen = DailyReadingGenerator.generateDay(LocalDate.of(2025, 1, 1));
        PeriodAggregate day = BillingCalculator.calculateDay(
                new DayConsumption(gen.date(), gen.consumptionKwh(), gen.pvKwh(), gen.gridKwh()), TARIFF_2025);

        assertThat(day.consumptionKwh()).isEqualByComparingTo("9.77");
        assertThat(day.includesBasePrice()).isFalse();
        assertThat(day.baseCostGross()).isEqualByComparingTo("0.00");
        assertThat(day.energyCostGross()).isEqualByComparingTo("3.14");
        assertThat(day.totalCostGross()).isEqualByComparingTo("3.14");
        assertThat(day.counterfactualGross()).isEqualByComparingTo("3.49");
        assertThat(day.savingsGross()).isEqualByComparingTo("0.35");
        assertThat(day.complete()).isTrue();
        assertThat(day.invoiced()).isFalse();
        assertThat(day.provisional()).isFalse();
    }

    @Test
    void january2025DailySumDiffersFromMonthlyInvoiceEnergyGross() {
        List<DayConsumption> janDays = generateDays(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31));

        BigDecimal sumOfDailyEnergyGross = BillingCalculator.ZERO_2;
        for (DayConsumption d : janDays) {
            sumOfDailyEnergyGross = sumOfDailyEnergyGross.add(
                    BillingCalculator.calculateDay(d, TARIFF_2025).energyCostGross());
        }
        assertThat(sumOfDailyEnergyGross).isEqualByComparingTo("83.60");

        MonthlyBillingResult jan = BillingCalculator.calculateMonth(YearMonth.of(2025, 1), janDays, SEED_TARIFFS, null);
        assertThat(jan.aggregate().consumptionKwh()).isEqualByComparingTo("260.04");
        assertThat(jan.aggregate().pvKwh()).isEqualByComparingTo("35.11");
        assertThat(jan.aggregate().gridKwh()).isEqualByComparingTo("224.93");
        assertThat(jan.energyNet()).isEqualByComparingTo("70.21");
        assertThat(jan.aggregate().energyCostGross()).isEqualByComparingTo("83.55");
        assertThat(jan.baseNet()).isEqualByComparingTo("9.00");
        assertThat(jan.netAmount()).isEqualByComparingTo("79.21");
        assertThat(jan.vatAmount()).isEqualByComparingTo("15.05");
        assertThat(jan.grossAmount()).isEqualByComparingTo("94.26");
        assertThat(jan.counterfactualGross()).isEqualByComparingTo("104.73");
        assertThat(jan.aggregate().savingsGross()).isEqualByComparingTo("10.47");
        assertThat(jan.aggregate().pvSharePercent()).isEqualByComparingTo("13.5");
        assertThat(jan.aggregate().co2Kg()).isEqualByComparingTo("14.7");
        assertThat(jan.aggregate().effectivePriceGrossCt()).isEqualByComparingTo("36.25");
    }

    @Test
    void november2026AndProvisionalDecember2026MatchWorkedExamples() {
        List<DayConsumption> novDays = generateDays(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        MonthlyBillingResult nov =
                BillingCalculator.calculateMonth(YearMonth.of(2026, 11), novDays, SEED_TARIFFS, null);

        assertThat(nov.aggregate().consumptionKwh()).isEqualByComparingTo("251.30");
        assertThat(nov.aggregate().pvKwh()).isEqualByComparingTo("34.85");
        assertThat(nov.aggregate().gridKwh()).isEqualByComparingTo("216.45");
        assertThat(nov.energyNet()).isEqualByComparingTo("72.37");
        assertThat(nov.baseNet()).isEqualByComparingTo("9.45");
        assertThat(nov.netAmount()).isEqualByComparingTo("81.82");
        assertThat(nov.vatAmount()).isEqualByComparingTo("15.55");
        assertThat(nov.grossAmount()).isEqualByComparingTo("97.37");
        assertThat(nov.counterfactualGross()).isEqualByComparingTo("108.19");
        assertThat(nov.aggregate().savingsGross()).isEqualByComparingTo("10.82");
        assertThat(nov.aggregate().energyCostGross()).isEqualByComparingTo("86.12");
        assertThat(nov.aggregate().baseCostGross()).isEqualByComparingTo("11.25");
        assertThat(nov.aggregate().pvSharePercent()).isEqualByComparingTo("13.9");
        assertThat(nov.aggregate().co2Kg()).isEqualByComparingTo("14.6");
        assertThat(nov.aggregate().effectivePriceGrossCt()).isEqualByComparingTo("38.75");

        List<DayConsumption> decDays = generateDays(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10));
        MonthlyBillingResult dec = BillingCalculator.calculateMonth(
                YearMonth.of(2026, 12), decDays, SEED_TARIFFS, LocalDate.of(2027, 1, 2));

        assertThat(dec.aggregate().provisional()).isTrue();
        assertThat(dec.aggregate().complete()).isFalse();
        assertThat(dec.aggregate().includesBasePrice()).isTrue();
        assertThat(dec.aggregate().consumptionKwh()).isEqualByComparingTo("85.66");
        assertThat(dec.aggregate().pvKwh()).isEqualByComparingTo("7.86");
        assertThat(dec.aggregate().gridKwh()).isEqualByComparingTo("77.80");
        assertThat(dec.energyNet()).isEqualByComparingTo("24.67");
        assertThat(dec.baseNet()).isEqualByComparingTo("3.05");
        assertThat(dec.netAmount()).isEqualByComparingTo("27.72");
        assertThat(dec.vatAmount()).isEqualByComparingTo("5.27");
        assertThat(dec.grossAmount()).isEqualByComparingTo("32.99");
        assertThat(dec.counterfactualGross()).isEqualByComparingTo("36.65");
        assertThat(dec.aggregate().savingsGross()).isEqualByComparingTo("3.66");
        assertThat(dec.aggregate().invoiceExpectedOn()).isEqualTo(LocalDate.of(2027, 1, 2));

        // Empty month returns provisional zeros
        MonthlyBillingResult emptyDec = BillingCalculator.calculateMonth(
                YearMonth.of(2026, 12), List.of(), SEED_TARIFFS, LocalDate.of(2027, 1, 2));
        assertThat(emptyDec.aggregate().days()).isZero();
        assertThat(emptyDec.aggregate().provisional()).isTrue();
        assertThat(emptyDec.grossAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void march16SplitPriceFixtureMatchesSection76() {
        TariffRate firstHalf = new TariffRate(
                UUID.fromString("00000000-0000-4000-8000-000000000021"),
                "Mieterstrom Solar",
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2026, 3, 15),
                new BigDecimal("0.270000"),
                new BigDecimal("9.00"),
                "Grundversorgung (Vergleichstarif)",
                new BigDecimal("0.300000"),
                new BigDecimal("10.00"),
                new BigDecimal("0.19"));
        TariffRate secondHalf = new TariffRate(
                UUID.fromString("00000000-0000-4000-8000-000000000022"),
                "Mieterstrom Solar",
                LocalDate.of(2026, 3, 16),
                null,
                new BigDecimal("0.288000"),
                new BigDecimal("9.45"),
                "Grundversorgung (Vergleichstarif)",
                new BigDecimal("0.320000"),
                new BigDecimal("10.50"),
                new BigDecimal("0.19"));

        List<DayConsumption> marchDays = new ArrayList<>();
        // 15 days summing to 100.00 kWh (14 days * 6.00 + 1 day * 16.00)
        for (int d = 1; d <= 15; d++) {
            BigDecimal kwh = d == 15 ? new BigDecimal("16.00") : new BigDecimal("6.00");
            marchDays.add(new DayConsumption(LocalDate.of(2026, 3, d), kwh, BillingCalculator.ZERO_2, kwh));
        }
        // 16 days summing to 110.00 kWh (15 days * 6.00 + 1 day * 20.00)
        for (int d = 16; d <= 31; d++) {
            BigDecimal kwh = d == 31 ? new BigDecimal("20.00") : new BigDecimal("6.00");
            marchDays.add(new DayConsumption(LocalDate.of(2026, 3, d), kwh, BillingCalculator.ZERO_2, kwh));
        }

        MonthlyBillingResult split = BillingCalculator.calculateMonth(
                YearMonth.of(2026, 3), marchDays, List.of(firstHalf, secondHalf), null);

        assertThat(split.energyNet()).isEqualByComparingTo("58.68");
        assertThat(split.baseNet()).isEqualByComparingTo("9.23");
        assertThat(split.netAmount()).isEqualByComparingTo("67.91");
        assertThat(split.vatAmount()).isEqualByComparingTo("12.90");
        assertThat(split.grossAmount()).isEqualByComparingTo("80.81");
        assertThat(split.lines()).hasSize(4);
        assertThat(split.lines().get(0).lineType()).isEqualTo(InvoiceLineType.ENERGY);
        assertThat(split.lines().get(0).netAmount()).isEqualByComparingTo("27.00");
        assertThat(split.lines().get(1).lineType()).isEqualTo(InvoiceLineType.ENERGY);
        assertThat(split.lines().get(1).netAmount()).isEqualByComparingTo("31.68");
        assertThat(split.lines().get(2).lineType()).isEqualTo(InvoiceLineType.BASE);
        assertThat(split.lines().get(2).netAmount()).isEqualByComparingTo("4.35");
        assertThat(split.lines().get(3).lineType()).isEqualTo(InvoiceLineType.BASE);
        assertThat(split.lines().get(3).netAmount()).isEqualByComparingTo("4.88");
    }

    @Test
    void full2025AndAllTwelveMonthsOf2026MatchSection77Table() {
        List<PeriodAggregate> months2025 = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(2025, m);
            List<DayConsumption> days = generateDays(ym.atDay(1), ym.atEndOfMonth());
            months2025.add(BillingCalculator.calculateMonth(ym, days, SEED_TARIFFS, null)
                    .aggregate());
        }
        PeriodAggregate year2025 = BillingCalculator.aggregateYear(2025, months2025);
        assertThat(year2025.consumptionKwh()).isEqualByComparingTo("2592.24");
        assertThat(year2025.pvKwh()).isEqualByComparingTo("1243.18");
        assertThat(year2025.savingsGross()).isEqualByComparingTo("106.84");

        String[][] expected2026 = {
            {"266.25", "102.49", "11.39"},
            {"181.21", "73.35", "8.15"},
            {"206.52", "82.03", "9.11"},
            {"235.46", "91.94", "10.22"},
            {"222.48", "87.49", "9.72"},
            {"198.28", "79.19", "8.81"},
            {"207.20", "82.25", "9.14"},
            {"220.80", "86.92", "9.66"},
            {"134.54", "57.36", "6.36"},
            {"246.30", "95.65", "10.64"},
            {"251.30", "97.37", "10.82"},
            {"85.66", "32.99", "3.66"}
        };

        List<PeriodAggregate> months2026 = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(2026, m);
            LocalDate end = m == 12 ? LocalDate.of(2026, 12, 10) : ym.atEndOfMonth();
            List<DayConsumption> days = generateDays(ym.atDay(1), end);
            PeriodAggregate agg = BillingCalculator.calculateMonth(ym, days, SEED_TARIFFS, null)
                    .aggregate();
            assertThat(agg.consumptionKwh()).as("2026-%02d kWh", m).isEqualByComparingTo(expected2026[m - 1][0]);
            assertThat(agg.totalCostGross()).as("2026-%02d gross", m).isEqualByComparingTo(expected2026[m - 1][1]);
            assertThat(agg.savingsGross()).as("2026-%02d savings", m).isEqualByComparingTo(expected2026[m - 1][2]);
            months2026.add(agg);
        }

        PeriodAggregate year2026 = BillingCalculator.aggregateYear(2026, months2026);
        assertThat(year2026.consumptionKwh()).isEqualByComparingTo("2456.00");
        assertThat(year2026.pvKwh()).isEqualByComparingTo("1252.59");
        assertThat(year2026.savingsGross()).isEqualByComparingTo("107.68");
    }

    @Test
    void ibanMaskingMatchesSection13Format() {
        assertThat(InvoicePdfRenderer.maskIban("DE89370400440532013000")).isEqualTo("DE89 **** **** **** **30 00");
        assertThat(InvoicePdfRenderer.maskIban("DE89 3704 0044 0532 0130 00")).isEqualTo("DE89 **** **** **** **30 00");
    }

    @Test
    void dailyAverageDeltaPercentMatchesGoldenClockAndNullEdges() {
        assertThat(BillingCalculator.dailyAverageDeltaPercent(
                        new BigDecimal("85.66"), 10, new BigDecimal("251.30"), 30))
                .isEqualByComparingTo("2.3");
        assertThat(BillingCalculator.dailyAverageDeltaPercent(new BigDecimal("0.00"), 0, new BigDecimal("251.30"), 30))
                .isNull();
        assertThat(BillingCalculator.dailyAverageDeltaPercent(new BigDecimal("85.66"), 10, new BigDecimal("0.00"), 0))
                .isNull();
        assertThat(BillingCalculator.dailyAverageDeltaPercent(
                        new BigDecimal("70.00"), 10, new BigDecimal("300.00"), 30))
                .isEqualByComparingTo("-30.0");
    }

    private static List<DayConsumption> generateDays(LocalDate from, LocalDate to) {
        List<DayConsumption> list = new ArrayList<>();
        YearVacations vac = DailyReadingGenerator.vacationsForYear(from.getYear());
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            GeneratedDay g = DailyReadingGenerator.generateDay(d, vac);
            list.add(new DayConsumption(g.date(), g.consumptionKwh(), g.pvKwh(), g.gridKwh()));
        }
        return list;
    }
}
