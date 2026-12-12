package com.muster.mieterstrom.account.api;

import com.muster.mieterstrom.billing.api.TariffSnapshot;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record AccountSnapshot(
        CustomerDetails customer,
        ContractDetails contract,
        MeterDetails meter,
        PaymentDetails payment,
        TariffSnapshot tariff) {

    public String serviceAddress() {
        return customer.street() + ", " + customer.postalCode() + " " + customer.city();
    }

    public record CustomerDetails(
            String customerNumber, String fullName, String street, String postalCode, String city, String email) {}

    public record ContractDetails(
            String contractNumber, LocalDate startDate, String status, String tariffName, String noticePeriod) {}

    public record MeterDetails(
            String meterNumber,
            String maloId,
            @Nullable LocalDate lastReadingDate,
            @Nullable BigDecimal lastReadingKwh) {}

    public record PaymentDetails(
            String paymentMethod,
            String accountHolder,
            String iban,
            String mandateReference,
            LocalDate mandateSignedOn,
            String invoiceDelivery) {}
}
