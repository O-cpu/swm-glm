package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TariffRate(
        UUID id,
        String name,
        LocalDate validFrom,
        @Nullable LocalDate validTo,
        BigDecimal energyPriceNet,
        BigDecimal basePriceNet,
        String referenceName,
        BigDecimal referenceEnergyPriceNet,
        BigDecimal referenceBasePriceNet,
        BigDecimal vatRate) {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public boolean appliesOn(LocalDate date) {
        return !date.isBefore(validFrom) && (validTo == null || !date.isAfter(validTo));
    }

    public BigDecimal vatMultiplier() {
        return BigDecimal.ONE.add(vatRate);
    }

    public BigDecimal energyPriceGrossCt() {
        return energyPriceNet.multiply(vatMultiplier()).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal basePriceGrossEur() {
        return basePriceNet.multiply(vatMultiplier()).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal referenceEnergyPriceGrossCt() {
        return referenceEnergyPriceNet
                .multiply(vatMultiplier())
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal referenceBasePriceGrossEur() {
        return referenceBasePriceNet.multiply(vatMultiplier()).setScale(2, RoundingMode.HALF_UP);
    }
}
