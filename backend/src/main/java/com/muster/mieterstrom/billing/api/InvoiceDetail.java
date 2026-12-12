package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.CalculatedInvoiceLine;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record InvoiceDetail(
        InvoiceSummary summary,
        BigDecimal energyNet,
        BigDecimal baseNet,
        BigDecimal counterfactualGross,
        String meterNumber,
        String maloId,
        BigDecimal meterStartKwh,
        BigDecimal meterEndKwh,
        @Nullable BigDecimal priorYearKwh,
        @Nullable BigDecimal priorYearDeltaPercent,
        @Nullable BigDecimal annual2025Kwh,
        List<CalculatedInvoiceLine> lines,
        TariffSnapshot tariff) {}
