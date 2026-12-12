package com.muster.mieterstrom.billing.internal;

import com.muster.mieterstrom.billing.api.InvoiceCatchUp;
import com.muster.mieterstrom.billing.domain.BillingCalculator;
import com.muster.mieterstrom.billing.domain.CalculatedInvoiceLine;
import com.muster.mieterstrom.billing.domain.DayConsumption;
import com.muster.mieterstrom.billing.domain.MonthlyBillingResult;
import com.muster.mieterstrom.billing.domain.TariffRate;
import com.muster.mieterstrom.billing.persistence.InvoiceEntity;
import com.muster.mieterstrom.billing.persistence.InvoiceRepository;
import com.muster.mieterstrom.billing.persistence.TariffEntity;
import com.muster.mieterstrom.billing.persistence.TariffRepository;
import com.muster.mieterstrom.metering.api.DailyReadingRecord;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.shared.BerlinClockConfig;
import com.muster.mieterstrom.shared.BillingProperties;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class InvoiceCatchUpImpl implements InvoiceCatchUp {

    private static final String INSERT_INVOICE_SQL = """
            INSERT INTO invoice (
                id,
                contract_id,
                invoice_number,
                billing_month,
                period_start,
                period_end,
                issued_on,
                collection_on,
                consumption_kwh,
                pv_kwh,
                grid_kwh,
                meter_start_kwh,
                meter_end_kwh,
                prior_year_kwh,
                energy_net,
                base_net,
                net_amount,
                vat_amount,
                gross_amount,
                counterfactual_gross,
                currency
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (contract_id, billing_month) DO NOTHING
            """;

    private static final String INSERT_LINE_SQL = """
            INSERT INTO invoice_line (
                id,
                invoice_id,
                position,
                line_type,
                description,
                period_start,
                period_end,
                quantity,
                unit,
                unit_price_net,
                net_amount
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (invoice_id, position) DO NOTHING
            """;

    private final ReadingQuery readingQuery;
    private final TariffRepository tariffRepository;
    private final InvoiceRepository invoiceRepository;
    private final JdbcTemplate jdbcTemplate;
    private final BillingProperties billingProperties;

    public InvoiceCatchUpImpl(
            ReadingQuery readingQuery,
            TariffRepository tariffRepository,
            InvoiceRepository invoiceRepository,
            JdbcTemplate jdbcTemplate,
            BillingProperties billingProperties) {
        this.readingQuery = readingQuery;
        this.tariffRepository = tariffRepository;
        this.invoiceRepository = invoiceRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.billingProperties = billingProperties;
    }

    @Override
    public int catchUpInvoices(Clock clock) {
        LocalDate availableThrough = readingQuery.availableThrough(clock);
        LocalDate todayBerlin =
                clock.instant().atZone(BerlinClockConfig.BERLIN_ZONE).toLocalDate();

        if (availableThrough.isBefore(BillingConstants.FIRST_BILLING_MONTH.atEndOfMonth())) {
            return 0;
        }

        List<TariffRate> tariffs = tariffRepository.findAllByOrderByValidFromAsc().stream()
                .map(TariffEntity::toDomain)
                .toList();

        Map<YearMonth, BigDecimal> consumptionByMonth = new HashMap<>();
        for (InvoiceEntity existing :
                invoiceRepository.findByContractIdOrderByBillingMonthDesc(BillingConstants.DEMO_CONTRACT_ID)) {
            consumptionByMonth.put(YearMonth.from(existing.getBillingMonth()), existing.getConsumptionKwh());
        }

        YearMonth lastCandidateMonth = YearMonth.from(availableThrough);
        int insertedCount = 0;

        for (YearMonth month = BillingConstants.FIRST_BILLING_MONTH;
                !month.isAfter(lastCandidateMonth);
                month = month.plusMonths(1)) {
            if (month.atEndOfMonth().isAfter(availableThrough)) {
                break;
            }

            LocalDate issuedOn = month.plusMonths(1).atDay(billingProperties.issueDayOfMonth());
            if (todayBerlin.isBefore(issuedOn)) {
                continue;
            }

            if (consumptionByMonth.containsKey(month)) {
                continue;
            }

            List<DailyReadingRecord> readings = readingQuery.findMonth(month, clock);
            if (readings.size() != month.lengthOfMonth()) {
                continue;
            }

            List<DayConsumption> dayConsumptions = readings.stream()
                    .map(r -> new DayConsumption(r.date(), r.consumptionKwh(), r.pvKwh(), r.gridKwh()))
                    .toList();
            MonthlyBillingResult calculated = BillingCalculator.calculateMonth(month, dayConsumptions, tariffs, null);

            BigDecimal meterStartKwh = readingQuery.meterReadingAtStartOf(month.atDay(1));
            BigDecimal meterEndKwh = readings.getLast().meterReadingKwh();
            BigDecimal priorYearKwh = consumptionByMonth.get(month.minusYears(1));
            LocalDate collectionOn = month.plusMonths(1).atDay(billingProperties.collectionDayOfMonth());
            String invoiceNumber = formatInvoiceNumber(month);
            UUID invoiceId = UUID.randomUUID();

            int inserted = jdbcTemplate.update(
                    INSERT_INVOICE_SQL,
                    invoiceId,
                    BillingConstants.DEMO_CONTRACT_ID,
                    invoiceNumber,
                    Date.valueOf(month.atDay(1)),
                    Date.valueOf(month.atDay(1)),
                    Date.valueOf(month.atEndOfMonth()),
                    Date.valueOf(issuedOn),
                    Date.valueOf(collectionOn),
                    calculated.aggregate().consumptionKwh(),
                    calculated.aggregate().pvKwh(),
                    calculated.aggregate().gridKwh(),
                    meterStartKwh,
                    meterEndKwh,
                    priorYearKwh,
                    calculated.energyNet(),
                    calculated.baseNet(),
                    calculated.netAmount(),
                    calculated.vatAmount(),
                    calculated.grossAmount(),
                    calculated.counterfactualGross(),
                    "EUR");

            if (inserted > 0) {
                for (CalculatedInvoiceLine line : calculated.lines()) {
                    jdbcTemplate.update(
                            INSERT_LINE_SQL,
                            UUID.randomUUID(),
                            invoiceId,
                            line.position(),
                            line.lineType().name(),
                            line.description(),
                            Date.valueOf(line.periodStart()),
                            Date.valueOf(line.periodEnd()),
                            line.quantity(),
                            line.unit(),
                            line.unitPriceNet(),
                            line.netAmount());
                }
                consumptionByMonth.put(month, calculated.aggregate().consumptionKwh());
                insertedCount++;
            }
        }

        return insertedCount;
    }

    public static String formatInvoiceNumber(YearMonth month) {
        return String.format("RE-%04d-%02d", month.getYear(), month.getMonthValue());
    }
}
