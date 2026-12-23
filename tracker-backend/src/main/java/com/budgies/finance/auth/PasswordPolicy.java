package com.budgies.finance.auth;

// Password rules shared by the request DTOs, the @StrongPassword validator and the service layer.
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;
    public static final int REQUIRED_CHARACTER_CLASSES = 3;

    public static final String LENGTH_MESSAGE =
            "Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters.";
    public static final String COMPLEXITY_MESSAGE =
            "Password must contain at least " + REQUIRED_CHARACTER_CLASSES
                    + " of: uppercase letter, lowercase letter, digit, special character.";

    private PasswordPolicy() {
    }

    // Returns null when the password is acceptable, otherwise the reason it was rejected.
    public static String validate(String password) {
        if (password == null || password.isBlank()) {
            return "Password is required.";
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            return LENGTH_MESSAGE;
        }
        if (characterClassCount(password) < REQUIRED_CHARACTER_CLASSES) {
            return COMPLEXITY_MESSAGE;
        }
        return null;
    }

    // Distinct classes present among: uppercase, lowercase, digit, special. Whitespace is
    // permitted (passphrases) but belongs to no class.
    public static int characterClassCount(String password) {
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isUpperCase(c)) {
                upper = true;
            } else if (Character.isLowerCase(c)) {
                lower = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            } else if (!Character.isWhitespace(c)) {
                special = true;
            }
        }
        int count = 0;
        if (upper) {
            count++;
        }
        if (lower) {
            count++;
        }
        if (digit) {
            count++;
        }
        if (special) {
            count++;
        }
        return count;
    }
}
