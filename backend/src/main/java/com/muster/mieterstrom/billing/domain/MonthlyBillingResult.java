package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

public record MonthlyBillingResult(
        YearMonth yearMonth,
        PeriodAggregate aggregate,
        BigDecimal energyNet,
        BigDecimal baseNet,
        BigDecimal netAmount,
        BigDecimal vatAmount,
        BigDecimal grossAmount,
        BigDecimal counterfactualGross,
        List<CalculatedInvoiceLine> lines) {}
