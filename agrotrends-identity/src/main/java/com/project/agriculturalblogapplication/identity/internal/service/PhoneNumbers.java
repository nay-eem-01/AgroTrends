package com.project.agriculturalblogapplication.identity.internal.service;

import java.util.regex.Pattern;

public final class PhoneNumbers {

    public static final String DEFAULT_COUNTRY_CODE = "+880";

    private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{7,14}");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s().-]");

    private PhoneNumbers() {}

    public static String normalise(String countryCode, String number) {
        if (number == null || number.isBlank()) {
            return null;
        }
        String digits = SEPARATORS.matcher(number.strip()).replaceAll("");
        if (digits.startsWith("+")) {
            return valid(digits);
        }
        String code = countryCode == null || countryCode.isBlank() ? DEFAULT_COUNTRY_CODE : countryCode.strip();
        if (!code.startsWith("+")) {
            code = "+" + code;
        }
        if (digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return valid(code + digits);
    }

    public static String normalise(String number) {
        return normalise(null, number);
    }

    private static String valid(String candidate) {
        return E164.matcher(candidate).matches() ? candidate : null;
    }
}
