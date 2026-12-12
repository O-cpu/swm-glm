package com.muster.mieterstrom.account.api;

import org.jspecify.annotations.Nullable;

public record PaymentDetailsCommand(
        @Nullable String paymentMethod,
        @Nullable String accountHolder,
        @Nullable String iban,
        @Nullable String invoiceDelivery) {}
