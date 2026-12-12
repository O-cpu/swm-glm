package com.muster.mieterstrom.billing.persistence;

import com.muster.mieterstrom.billing.domain.TariffRate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "tariff")
public class TariffEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "energy_price_net", nullable = false, precision = 12, scale = 6)
    private BigDecimal energyPriceNet;

    @Column(name = "base_price_net", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePriceNet;

    @Column(name = "reference_name", nullable = false, length = 120)
    private String referenceName;

    @Column(name = "reference_energy_price_net", nullable = false, precision = 12, scale = 6)
    private BigDecimal referenceEnergyPriceNet;

    @Column(name = "reference_base_price_net", nullable = false, precision = 12, scale = 2)
    private BigDecimal referenceBasePriceNet;

    @Column(name = "vat_rate", nullable = false, precision = 4, scale = 2)
    private BigDecimal vatRate;

    protected TariffEntity() {}

    public TariffRate toDomain() {
        return new TariffRate(
                id,
                name,
                validFrom,
                validTo,
                energyPriceNet,
                basePriceNet,
                referenceName,
                referenceEnergyPriceNet,
                referenceBasePriceNet,
                vatRate);
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }
}
