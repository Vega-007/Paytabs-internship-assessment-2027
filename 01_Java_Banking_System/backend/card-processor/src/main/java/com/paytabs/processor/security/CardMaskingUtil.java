package com.paytabs.processor.security;

public final class CardMaskingUtil {

    private CardMaskingUtil() {
    }

    public static String mask(String cardNumber) {
        if (cardNumber == null || cardNumber.isBlank()) {
            return "****";
        }
        String digits = cardNumber.trim();
        if (digits.length() < 8) {
            return "****" + digits.substring(Math.max(0, digits.length() - 4));
        }
        String prefix = digits.substring(0, 4);
        String suffix = digits.substring(digits.length() - 4);
        return prefix + " **** **** " + suffix;
    }
}
