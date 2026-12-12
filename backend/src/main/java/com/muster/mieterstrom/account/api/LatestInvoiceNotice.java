package com.muster.mieterstrom.account.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public record LatestInvoiceNotice(
        String invoiceNumber, YearMonth billingMonth, LocalDate issuedOn, BigDecimal grossAmount) {}
