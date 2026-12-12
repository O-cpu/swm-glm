package com.muster.mieterstrom.account.domain;

import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class IbanValidator {

    private static final Pattern BASIC_IBAN = Pattern.compile("^[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}$");

    private IbanValidator() {}

    public static String normalize(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (!Character.isWhitespace(c)) {
                sb.append(c);
            }
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }

    public static boolean isValid(@Nullable String raw) {
        String iban = normalize(raw);
        if (iban.length() < 15 || iban.length() > 34) {
            return false;
        }
        if (!BASIC_IBAN.matcher(iban).matches()) {
            return false;
        }
        if (iban.startsWith("DE") && iban.length() != 22) {
            return false;
        }

        // ISO 13616 mod-97 check: move first 4 chars to the end, expand letters A=10..Z=35.
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        int remainder = 0;
        for (int i = 0; i < rearranged.length(); i++) {
            char ch = rearranged.charAt(i);
            if (ch >= '0' && ch <= '9') {
                remainder = (remainder * 10 + (ch - '0')) % 97;
            } else if (ch >= 'A' && ch <= 'Z') {
                int value = ch - 'A' + 10;
                remainder = (remainder * 10 + (value / 10)) % 97;
                remainder = (remainder * 10 + (value % 10)) % 97;
            } else {
                return false;
            }
        }
        return remainder == 1;
    }
}
