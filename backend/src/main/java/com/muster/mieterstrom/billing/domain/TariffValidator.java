package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class TariffValidator {

    public static final LocalDate REQUIRED_COVERAGE_START = LocalDate.of(2025, 1, 1);
    public static final BigDecimal MAX_CAP_RATIO = new BigDecimal("0.90");
    public static final BigDecimal REQUIRED_VAT_RATE = new BigDecimal("0.19");

    private TariffValidator() {}

    public static void validate(List<TariffRate> tariffs) {
        if (tariffs == null || tariffs.isEmpty()) {
            throw new IllegalStateException("Tariff table must not be empty.");
        }

        List<TariffRate> sorted = tariffs.stream()
                .sorted(Comparator.comparing(TariffRate::validFrom))
                .toList();

        if (sorted.getFirst().validFrom().isAfter(REQUIRED_COVERAGE_START)) {
            throw new IllegalStateException(
                    "Tariff rows must cover " + REQUIRED_COVERAGE_START + " onward without gap.");
        }

        int openEndedCount = 0;
        for (int i = 0; i < sorted.size(); i++) {
            TariffRate row = sorted.get(i);
            validateSingleRow(row);

            if (row.validTo() == null) {
                openEndedCount++;
                if (i != sorted.size() - 1) {
                    throw new IllegalStateException("Open-ended tariff row must be the last chronological row.");
                }
            } else if (row.validTo().isBefore(row.validFrom())) {
                throw new IllegalStateException("Tariff valid_to precedes valid_from for tariff " + row.id());
            }

            if (i > 0) {
                TariffRate prev = sorted.get(i - 1);
                if (prev.validTo() == null || !prev.validTo().plusDays(1).equals(row.validFrom())) {
                    throw new IllegalStateException("Tariff rows must be contiguous without gaps or overlaps between "
                            + prev.id()
                            + " and "
                            + row.id());
                }
            }
        }

        if (openEndedCount != 1) {
            throw new IllegalStateException(
                    "Exactly one tariff row must be open-ended (found " + openEndedCount + ").");
        }
    }

    private static void validateSingleRow(TariffRate row) {
        if (row.vatRate().compareTo(REQUIRED_VAT_RATE) != 0) {
            throw new IllegalStateException(
                    "Tariff " + row.id() + " must have vat_rate 0.19 (found " + row.vatRate() + ").");
        }

        BigDecimal maxEnergyNet = row.referenceEnergyPriceNet().multiply(MAX_CAP_RATIO);
        if (row.energyPriceNet().compareTo(maxEnergyNet) > 0) {
            throw new IllegalStateException(
                    "Tariff " + row.id() + " energy_price_net exceeds 90 % cap of reference_energy_price_net.");
        }

        BigDecimal maxBaseNet = row.referenceBasePriceNet().multiply(MAX_CAP_RATIO);
        if (row.basePriceNet().compareTo(maxBaseNet) > 0) {
            throw new IllegalStateException(
                    "Tariff " + row.id() + " base_price_net exceeds 90 % cap of reference_base_price_net.");
        }
    }
}
