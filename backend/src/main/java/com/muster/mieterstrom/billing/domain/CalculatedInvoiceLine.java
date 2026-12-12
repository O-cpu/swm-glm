package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CalculatedInvoiceLine(
        int position,
        InvoiceLineType lineType,
        String description,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal quantity,
        String unit,
        BigDecimal unitPriceNet,
        BigDecimal netAmount) {}
