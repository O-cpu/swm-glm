package com.muster.mieterstrom.billing.api;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceListResult(
        int openCount, BigDecimal openGrossAmount, BigDecimal paidGrossAmount, List<InvoiceSummary> invoices) {}
