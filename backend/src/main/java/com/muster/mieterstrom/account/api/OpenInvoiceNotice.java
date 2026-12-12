package com.muster.mieterstrom.account.api;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OpenInvoiceNotice(String invoiceNumber, LocalDate collectionOn, BigDecimal grossAmount) {}
