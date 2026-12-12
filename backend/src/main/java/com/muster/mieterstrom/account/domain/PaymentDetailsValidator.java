package com.muster.mieterstrom.account.domain;

import com.muster.mieterstrom.shared.FieldViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class PaymentDetailsValidator {

    public static final String METHOD_SEPA = "SEPA_DIRECT_DEBIT";
    public static final String METHOD_BANK_TRANSFER = "BANK_TRANSFER";
    private static final Set<String> ALLOWED_METHODS = Set.of(METHOD_SEPA, METHOD_BANK_TRANSFER);
    private static final Set<String> ALLOWED_DELIVERIES = Set.of("EMAIL", "POSTAL");
    private static final int MAX_ACCOUNT_HOLDER_LENGTH = 70;

    private PaymentDetailsValidator() {}

    public static List<FieldViolation> validate(
            @Nullable String paymentMethod,
            @Nullable String accountHolder,
            @Nullable String iban,
            @Nullable String invoiceDelivery) {
        List<FieldViolation> errors = new ArrayList<>();

        if (paymentMethod == null || !ALLOWED_METHODS.contains(paymentMethod)) {
            errors.add(new FieldViolation("paymentMethod", "paymentMethod.invalid"));
        }

        if (invoiceDelivery == null || !ALLOWED_DELIVERIES.contains(invoiceDelivery)) {
            errors.add(new FieldViolation("invoiceDelivery", "invoiceDelivery.invalid"));
        }

        if (accountHolder == null || accountHolder.isBlank()) {
            errors.add(new FieldViolation("accountHolder", "accountHolder.required"));
        } else if (!isValidAccountHolder(accountHolder)) {
            errors.add(new FieldViolation("accountHolder", "accountHolder.invalid"));
        }

        if (METHOD_SEPA.equals(paymentMethod)) {
            if (iban == null || iban.isBlank()) {
                errors.add(new FieldViolation("iban", "iban.required"));
            } else if (!IbanValidator.isValid(iban)) {
                errors.add(new FieldViolation("iban", "iban.invalid"));
            }
        }

        return List.copyOf(errors);
    }

    private static boolean isValidAccountHolder(String value) {
        if (value.isEmpty() || value.length() > MAX_ACCOUNT_HOLDER_LENGTH) {
            return false;
        }
        int i = 0;
        while (i < value.length()) {
            int cp = value.codePointAt(i);
            boolean allowed = Character.isLetter(cp) || cp == ' ' || cp == '.' || cp == '\'' || cp == '-';
            if (!allowed) {
                return false;
            }
            i += Character.charCount(cp);
        }
        return true;
    }
}
