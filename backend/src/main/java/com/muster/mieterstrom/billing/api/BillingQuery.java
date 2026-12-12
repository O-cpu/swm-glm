package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface BillingQuery {

    TariffSnapshot currentTariff(Clock clock);

    TariffSnapshot tariffForDate(LocalDate date);

    InvoiceListResult listInvoices(Clock clock);

    Optional<InvoiceDetail> findInvoice(String invoiceNumber, Clock clock);

    Optional<byte[]> renderInvoicePdf(String invoiceNumber, Clock clock);

    PeriodAggregate aggregateMonth(YearMonth yearMonth, Clock clock);

    Optional<PeriodAggregate> aggregateDay(LocalDate date, Clock clock);

    List<DayConsumptionSummary> aggregateDaysOfMonth(YearMonth yearMonth, Clock clock);

    List<YearConsumptionSummary> listYearConsumptions(Clock clock);

    DashboardBillingSnapshot dashboardSnapshot(Clock clock);
}
