package com.muster.mieterstrom.auth.domain;

public final class PasswordPolicy {

    private static final int MIN_LENGTH = 8;

    private PasswordPolicy() {}

    public static boolean isValid(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); ) {
            int cp = password.codePointAt(i);
            if (Character.isLetter(cp)) {
                hasLetter = true;
            } else if (Character.isDigit(cp)) {
                hasDigit = true;
            }
            if (hasLetter && hasDigit) {
                return true;
            }
            i += Character.charCount(cp);
        }
        return false;
    }
}
