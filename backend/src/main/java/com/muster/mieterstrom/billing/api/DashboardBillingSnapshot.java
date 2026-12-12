package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record DashboardBillingSnapshot(
        int openCount,
        BigDecimal openGrossAmount,
        @Nullable String openInvoiceNumber,
        @Nullable NextCollectionInfo nextCollection,
        MonthConsumptionSummary currentMonth,
        @Nullable MonthConsumptionSummary previousMonth,
        @Nullable BigDecimal dailyAverageDeltaPercent,
        int year,
        BigDecimal yearSavingsGross,
        BigDecimal yearPvKwh,
        BigDecimal yearConsumptionKwh,
        TariffSnapshot tariff,
        @Nullable InvoiceSummary lastInvoice,
        List<MonthConsumptionSummary> chartMonths) {

    public record NextCollectionInfo(
            LocalDate date, BigDecimal grossAmount, String invoiceNumber, InvoiceStatus status) {}
}
