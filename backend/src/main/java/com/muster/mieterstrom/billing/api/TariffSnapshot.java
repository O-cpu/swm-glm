package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.TariffRate;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TariffSnapshot(
        String name,
        LocalDate validFrom,
        BigDecimal energyPriceNet,
        BigDecimal basePriceNet,
        BigDecimal energyPriceGrossCt,
        BigDecimal basePriceGross,
        String referenceName,
        BigDecimal referenceEnergyPriceGrossCt,
        BigDecimal referenceBasePriceGross,
        String capPercent,
        String vatPercent) {

    public static TariffSnapshot fromDomain(TariffRate rate) {
        return new TariffSnapshot(
                rate.name(),
                rate.validFrom(),
                rate.energyPriceNet(),
                rate.basePriceNet(),
                rate.energyPriceGrossCt(),
                rate.basePriceGrossEur(),
                rate.referenceName(),
                rate.referenceEnergyPriceGrossCt(),
                rate.referenceBasePriceGrossEur(),
                "90",
                "19");
    }
}
