package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record PeriodAggregate(
        LocalDate from,
        LocalDate to,
        int days,
        boolean complete,
        boolean invoiced,
        boolean provisional,
        boolean includesBasePrice,
        BigDecimal consumptionKwh,
        BigDecimal pvKwh,
        BigDecimal gridKwh,
        BigDecimal pvSharePercent,
        BigDecimal energyCostGross,
        BigDecimal baseCostGross,
        BigDecimal totalCostGross,
        BigDecimal counterfactualGross,
        BigDecimal savingsGross,
        BigDecimal effectivePriceGrossCt,
        BigDecimal co2Kg,
        @Nullable String invoiceNumber,
        @Nullable LocalDate invoiceExpectedOn) {}
