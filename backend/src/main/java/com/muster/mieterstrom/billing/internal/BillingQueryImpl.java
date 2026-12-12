package com.muster.mieterstrom.billing.internal;

import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.DashboardBillingSnapshot;
import com.muster.mieterstrom.billing.api.DayConsumptionSummary;
import com.muster.mieterstrom.billing.api.InvoiceDetail;
import com.muster.mieterstrom.billing.api.InvoiceListResult;
import com.muster.mieterstrom.billing.api.InvoiceSummary;
import com.muster.mieterstrom.billing.api.MonthConsumptionSummary;
import com.muster.mieterstrom.billing.api.TariffSnapshot;
import com.muster.mieterstrom.billing.api.YearConsumptionSummary;
import com.muster.mieterstrom.billing.domain.BillingCalculator;
import com.muster.mieterstrom.billing.domain.CalculatedInvoiceLine;
import com.muster.mieterstrom.billing.domain.DayConsumption;
import com.muster.mieterstrom.billing.domain.InvoiceLineType;
import com.muster.mieterstrom.billing.domain.InvoiceStatus;
import com.muster.mieterstrom.billing.domain.InvoiceStatusResolver;
import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import com.muster.mieterstrom.billing.domain.TariffRate;
import com.muster.mieterstrom.billing.pdf.InvoicePdfData;
import com.muster.mieterstrom.billing.pdf.InvoicePdfRenderer;
import com.muster.mieterstrom.billing.persistence.InvoiceEntity;
import com.muster.mieterstrom.billing.persistence.InvoiceLineEntity;
import com.muster.mieterstrom.billing.persistence.InvoiceLineRepository;
import com.muster.mieterstrom.billing.persistence.InvoiceRepository;
import com.muster.mieterstrom.billing.persistence.TariffEntity;
import com.muster.mieterstrom.billing.persistence.TariffRepository;
import com.muster.mieterstrom.metering.api.DailyReadingRecord;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.shared.BerlinClockConfig;
import com.muster.mieterstrom.shared.BillingProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BillingQueryImpl implements BillingQuery {

    private final ReadingQuery readingQuery;
    private final TariffRepository tariffRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final BillingPartyQuery billingPartyQuery;
    private final InvoicePdfRenderer invoicePdfRenderer;
    private final BillingProperties billingProperties;

    public BillingQueryImpl(
            ReadingQuery readingQuery,
            TariffRepository tariffRepository,
            InvoiceRepository invoiceRepository,
            InvoiceLineRepository invoiceLineRepository,
            BillingPartyQuery billingPartyQuery,
            InvoicePdfRenderer invoicePdfRenderer,
            BillingProperties billingProperties) {
        this.readingQuery = readingQuery;
        this.tariffRepository = tariffRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.billingPartyQuery = billingPartyQuery;
        this.invoicePdfRenderer = invoicePdfRenderer;
        this.billingProperties = billingProperties;
    }

    @Override
    public TariffSnapshot currentTariff(Clock clock) {
        LocalDate todayBerlin = todayBerlin(clock);
        return tariffForDate(todayBerlin);
    }

    @Override
    public TariffSnapshot tariffForDate(LocalDate date) {
        List<TariffRate> tariffs = loadTariffs();
        return TariffSnapshot.fromDomain(BillingCalculator.resolveTariffForDate(date, tariffs));
    }

    @Override
    public InvoiceListResult listInvoices(Clock clock) {
        LocalDate todayBerlin = todayBerlin(clock);
        List<InvoiceEntity> entities =
                invoiceRepository.findByContractIdOrderByBillingMonthDesc(BillingConstants.DEMO_CONTRACT_ID).stream()
                        .filter(inv -> !inv.getIssuedOn().isAfter(todayBerlin))
                        .toList();

        int openCount = 0;
        BigDecimal openGross = BillingCalculator.ZERO_2;
        BigDecimal paidGross = BillingCalculator.ZERO_2;
        List<InvoiceSummary> summaries = new ArrayList<>(entities.size());

        for (InvoiceEntity entity : entities) {
            InvoiceSummary summary = toSummary(entity, todayBerlin);
            summaries.add(summary);
            if (summary.status() == InvoiceStatus.PAID) {
                paidGross = paidGross.add(summary.grossAmount());
            } else {
                openCount++;
                openGross = openGross.add(summary.grossAmount());
            }
        }

        return new InvoiceListResult(
                openCount,
                BillingCalculator.scale2(openGross),
                BillingCalculator.scale2(paidGross),
                List.copyOf(summaries));
    }

    @Override
    public Optional<InvoiceDetail> findInvoice(String invoiceNumber, Clock clock) {
        LocalDate todayBerlin = todayBerlin(clock);
        return invoiceRepository
                .findByInvoiceNumber(invoiceNumber)
                .filter(inv -> !inv.getIssuedOn().isAfter(todayBerlin))
                .map(entity -> toDetail(entity, todayBerlin, clock));
    }

    @Override
    public Optional<byte[]> renderInvoicePdf(String invoiceNumber, Clock clock) {
        return findInvoice(invoiceNumber, clock).map(detail -> {
            BillingPartyQuery.BillingPartyInfo party = billingPartyQuery.loadDemoParty();
            InvoicePdfData pdfData = new InvoicePdfData(
                    detail,
                    party.customerNumber(),
                    party.customerFullName(),
                    party.customerStreet(),
                    party.customerPostalCode(),
                    party.customerCity(),
                    party.contractNumber(),
                    party.mandateReference(),
                    party.rawIban());
            return invoicePdfRenderer.render(pdfData);
        });
    }

    @Override
    public PeriodAggregate aggregateMonth(YearMonth yearMonth, Clock clock) {
        LocalDate todayBerlin = todayBerlin(clock);
        Optional<InvoiceEntity> stored = invoiceRepository
                .findByContractIdAndBillingMonth(BillingConstants.DEMO_CONTRACT_ID, yearMonth.atDay(1))
                .filter(inv -> !inv.getIssuedOn().isAfter(todayBerlin));

        if (stored.isPresent()) {
            return aggregateFromEntity(stored.get());
        }

        List<DayConsumption> days = readingQuery.findMonth(yearMonth, clock).stream()
                .map(r -> new DayConsumption(r.date(), r.consumptionKwh(), r.pvKwh(), r.gridKwh()))
                .toList();
        LocalDate expectedOn = yearMonth.plusMonths(1).atDay(billingProperties.issueDayOfMonth());
        return BillingCalculator.calculateMonth(yearMonth, days, loadTariffs(), expectedOn)
                .aggregate();
    }

    @Override
    public Optional<PeriodAggregate> aggregateDay(LocalDate date, Clock clock) {
        return readingQuery.findDay(date, clock).map(r -> {
            TariffRate tariff = BillingCalculator.resolveTariffForDate(r.date(), loadTariffs());
            return BillingCalculator.calculateDay(
                    new DayConsumption(r.date(), r.consumptionKwh(), r.pvKwh(), r.gridKwh()), tariff);
        });
    }

    @Override
    public List<DayConsumptionSummary> aggregateDaysOfMonth(YearMonth yearMonth, Clock clock) {
        List<DailyReadingRecord> readings = readingQuery.findMonth(yearMonth, clock);
        if (readings.isEmpty()) {
            return List.of();
        }
        List<TariffRate> tariffs = loadTariffs();
        return readings.stream()
                .map(r -> {
                    TariffRate tariff = BillingCalculator.resolveTariffForDate(r.date(), tariffs);
                    PeriodAggregate agg = BillingCalculator.calculateDay(
                            new DayConsumption(r.date(), r.consumptionKwh(), r.pvKwh(), r.gridKwh()), tariff);
                    return new DayConsumptionSummary(r.date(), agg);
                })
                .toList();
    }

    @Override
    public List<YearConsumptionSummary> listYearConsumptions(Clock clock) {
        LocalDate availableThrough = readingQuery.availableThrough(clock);
        if (availableThrough.isBefore(BillingConstants.FIRST_BILLING_MONTH.atDay(1))) {
            return List.of();
        }

        LocalDate todayBerlin = todayBerlin(clock);
        List<TariffRate> tariffs = loadTariffs();
        Map<YearMonth, InvoiceEntity> invoicesByMonth = new LinkedHashMap<>();
        for (InvoiceEntity inv :
                invoiceRepository.findByContractIdOrderByBillingMonthDesc(BillingConstants.DEMO_CONTRACT_ID)) {
            if (!inv.getIssuedOn().isAfter(todayBerlin)) {
                invoicesByMonth.put(YearMonth.from(inv.getBillingMonth()), inv);
            }
        }

        Map<Integer, List<MonthConsumptionSummary>> byYear = new LinkedHashMap<>();
        YearMonth lastMonth = YearMonth.from(availableThrough);

        for (YearMonth ym = BillingConstants.FIRST_BILLING_MONTH; !ym.isAfter(lastMonth); ym = ym.plusMonths(1)) {
            PeriodAggregate monthAgg;
            InvoiceEntity stored = invoicesByMonth.get(ym);
            if (stored != null) {
                monthAgg = aggregateFromEntity(stored);
            } else {
                List<DayConsumption> days = readingQuery.findMonth(ym, clock).stream()
                        .map(r -> new DayConsumption(r.date(), r.consumptionKwh(), r.pvKwh(), r.gridKwh()))
                        .toList();
                if (days.isEmpty()) {
                    continue;
                }
                LocalDate expectedOn = ym.plusMonths(1).atDay(billingProperties.issueDayOfMonth());
                monthAgg = BillingCalculator.calculateMonth(ym, days, tariffs, expectedOn)
                        .aggregate();
            }
            byYear.computeIfAbsent(ym.getYear(), k -> new ArrayList<>()).add(new MonthConsumptionSummary(ym, monthAgg));
        }

        List<YearConsumptionSummary> result = new ArrayList<>(byYear.size());
        for (Map.Entry<Integer, List<MonthConsumptionSummary>> entry : byYear.entrySet()) {
            int year = entry.getKey();
            List<MonthConsumptionSummary> months = List.copyOf(entry.getValue());
            List<PeriodAggregate> monthAggs =
                    months.stream().map(MonthConsumptionSummary::aggregate).toList();
            PeriodAggregate yearAgg = BillingCalculator.aggregateYear(year, monthAggs);
            result.add(new YearConsumptionSummary(year, yearAgg, months));
        }
        return List.copyOf(result);
    }

    @Override
    public DashboardBillingSnapshot dashboardSnapshot(Clock clock) {
        LocalDate todayBerlin = todayBerlin(clock);
        YearMonth currentYm = YearMonth.from(todayBerlin);
        YearMonth previousYm = currentYm.minusMonths(1);

        InvoiceListResult invoiceList = listInvoices(clock);
        InvoiceSummary lastInvoice =
                invoiceList.invoices().isEmpty() ? null : invoiceList.invoices().getFirst();

        InvoiceSummary nextOpen = invoiceList.invoices().stream()
                .filter(inv -> inv.status() != InvoiceStatus.PAID)
                .min(Comparator.comparing(InvoiceSummary::collectionOn))
                .orElse(null);

        String openInvoiceNumber = nextOpen != null ? nextOpen.invoiceNumber() : null;
        DashboardBillingSnapshot.NextCollectionInfo nextCollection = nextOpen != null
                ? new DashboardBillingSnapshot.NextCollectionInfo(
                        nextOpen.collectionOn(), nextOpen.grossAmount(), nextOpen.invoiceNumber(), nextOpen.status())
                : null;

        List<YearConsumptionSummary> years = listYearConsumptions(clock);
        Map<YearMonth, MonthConsumptionSummary> byMonth = new LinkedHashMap<>();
        List<MonthConsumptionSummary> completeMonths = new ArrayList<>();
        for (YearConsumptionSummary yearSummary : years) {
            for (MonthConsumptionSummary monthSummary : yearSummary.months()) {
                byMonth.put(monthSummary.yearMonth(), monthSummary);
                if (monthSummary.aggregate().complete()) {
                    completeMonths.add(monthSummary);
                }
            }
        }

        MonthConsumptionSummary currentMonth = byMonth.containsKey(currentYm)
                ? byMonth.get(currentYm)
                : new MonthConsumptionSummary(currentYm, aggregateMonth(currentYm, clock));

        MonthConsumptionSummary previousMonth = null;
        if (!previousYm.isBefore(BillingConstants.FIRST_BILLING_MONTH)) {
            previousMonth = byMonth.containsKey(previousYm)
                    ? byMonth.get(previousYm)
                    : new MonthConsumptionSummary(previousYm, aggregateMonth(previousYm, clock));
        }

        BigDecimal dailyAvgDelta = null;
        if (previousMonth != null && previousMonth.aggregate().complete()) {
            dailyAvgDelta = BillingCalculator.dailyAverageDeltaPercent(
                    currentMonth.aggregate().consumptionKwh(),
                    currentMonth.aggregate().days(),
                    previousMonth.aggregate().consumptionKwh(),
                    previousMonth.aggregate().days());
        }

        int currentYear = todayBerlin.getYear();
        YearConsumptionSummary currentYearSummary =
                years.stream().filter(y -> y.year() == currentYear).findFirst().orElse(null);
        BigDecimal yearSavings =
                currentYearSummary != null ? currentYearSummary.aggregate().savingsGross() : BillingCalculator.ZERO_2;
        BigDecimal yearPv =
                currentYearSummary != null ? currentYearSummary.aggregate().pvKwh() : BillingCalculator.ZERO_2;
        BigDecimal yearConsumption =
                currentYearSummary != null ? currentYearSummary.aggregate().consumptionKwh() : BillingCalculator.ZERO_2;

        int chartStart = Math.max(0, completeMonths.size() - 12);
        List<MonthConsumptionSummary> chartMonths =
                List.copyOf(completeMonths.subList(chartStart, completeMonths.size()));

        return new DashboardBillingSnapshot(
                invoiceList.openCount(),
                invoiceList.openGrossAmount(),
                openInvoiceNumber,
                nextCollection,
                currentMonth,
                previousMonth,
                dailyAvgDelta,
                currentYear,
                yearSavings,
                yearPv,
                yearConsumption,
                currentTariff(clock),
                lastInvoice,
                chartMonths);
    }

    private InvoiceDetail toDetail(InvoiceEntity entity, LocalDate todayBerlin, Clock clock) {
        InvoiceSummary summary = toSummary(entity, todayBerlin);
        BillingPartyQuery.BillingPartyInfo party = billingPartyQuery.loadDemoParty();
        List<CalculatedInvoiceLine> lines =
                invoiceLineRepository.findByInvoiceIdOrderByPositionAsc(entity.getId()).stream()
                        .map(BillingQueryImpl::toLine)
                        .toList();
        TariffRate tariff = BillingCalculator.resolveTariffForDate(entity.getPeriodEnd(), loadTariffs());
        BigDecimal priorYearDeltaPercent =
                BillingCalculator.percentDelta(entity.getConsumptionKwh(), entity.getPriorYearKwh());
        BigDecimal annual2025Kwh = summary.billingMonth().getYear() >= 2026 ? computeAnnual2025Kwh(clock) : null;

        return new InvoiceDetail(
                summary,
                BillingCalculator.scale2(entity.getEnergyNet()),
                BillingCalculator.scale2(entity.getBaseNet()),
                BillingCalculator.scale2(entity.getCounterfactualGross()),
                party.meterNumber(),
                party.maloId(),
                BillingCalculator.scale2(entity.getMeterStartKwh()),
                BillingCalculator.scale2(entity.getMeterEndKwh()),
                entity.getPriorYearKwh() != null ? BillingCalculator.scale2(entity.getPriorYearKwh()) : null,
                priorYearDeltaPercent,
                annual2025Kwh,
                lines,
                TariffSnapshot.fromDomain(tariff));
    }

    private @Nullable BigDecimal computeAnnual2025Kwh(Clock clock) {
        List<DailyReadingRecord> readings2025 =
                readingQuery.findRange(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), clock);
        if (readings2025.size() != 365) {
            return null;
        }
        BigDecimal sum = BillingCalculator.ZERO_2;
        for (DailyReadingRecord r : readings2025) {
            sum = sum.add(r.consumptionKwh());
        }
        return BillingCalculator.scale2(sum);
    }

    private InvoiceSummary toSummary(InvoiceEntity entity, LocalDate todayBerlin) {
        InvoiceStatus status = InvoiceStatusResolver.resolve(
                entity.getCollectionOn(), billingProperties.announcementLeadDays(), todayBerlin);
        BigDecimal savingsGross =
                BillingCalculator.scale2(entity.getCounterfactualGross().subtract(entity.getGrossAmount()));
        return new InvoiceSummary(
                entity.getInvoiceNumber(),
                YearMonth.from(entity.getBillingMonth()),
                entity.getPeriodStart(),
                entity.getPeriodEnd(),
                entity.getIssuedOn(),
                entity.getCollectionOn(),
                status,
                BillingCalculator.scale2(entity.getConsumptionKwh()),
                BillingCalculator.scale2(entity.getPvKwh()),
                BillingCalculator.scale2(entity.getGridKwh()),
                BillingCalculator.scale2(entity.getNetAmount()),
                BillingCalculator.scale2(entity.getVatAmount()),
                BillingCalculator.scale2(entity.getGrossAmount()),
                savingsGross);
    }

    private static PeriodAggregate aggregateFromEntity(InvoiceEntity entity) {
        return BillingCalculator.aggregateFromStoredInvoice(
                entity.getInvoiceNumber(),
                entity.getPeriodStart(),
                entity.getPeriodEnd(),
                entity.getConsumptionKwh(),
                entity.getPvKwh(),
                entity.getGridKwh(),
                entity.getEnergyNet(),
                entity.getBaseNet(),
                entity.getGrossAmount(),
                entity.getCounterfactualGross());
    }

    private static CalculatedInvoiceLine toLine(InvoiceLineEntity entity) {
        return new CalculatedInvoiceLine(
                entity.getPosition(),
                InvoiceLineType.valueOf(entity.getLineType()),
                entity.getDescription(),
                entity.getPeriodStart(),
                entity.getPeriodEnd(),
                entity.getQuantity(),
                entity.getUnit(),
                entity.getUnitPriceNet(),
                entity.getNetAmount());
    }

    private List<TariffRate> loadTariffs() {
        return tariffRepository.findAllByOrderByValidFromAsc().stream()
                .map(TariffEntity::toDomain)
                .toList();
    }

    private static LocalDate todayBerlin(Clock clock) {
        return clock.instant().atZone(BerlinClockConfig.BERLIN_ZONE).toLocalDate();
    }
}
