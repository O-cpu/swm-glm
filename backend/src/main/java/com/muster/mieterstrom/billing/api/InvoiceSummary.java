package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public record InvoiceSummary(
        String invoiceNumber,
        YearMonth billingMonth,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDate issuedOn,
        LocalDate collectionOn,
        InvoiceStatus status,
        BigDecimal consumptionKwh,
        BigDecimal pvKwh,
        BigDecimal gridKwh,
        BigDecimal netAmount,
        BigDecimal vatAmount,
        BigDecimal grossAmount,
        BigDecimal savingsGross) {}
