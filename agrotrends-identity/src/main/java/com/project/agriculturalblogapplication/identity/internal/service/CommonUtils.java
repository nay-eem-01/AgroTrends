package com.project.agriculturalblogapplication.identity.internal.service;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

final class CommonUtils {

    private CommonUtils() {}

    static String email(String raw, String lang) {
        String email = raw.strip().toLowerCase(Locale.ROOT);
        if (!isValidMail(email)) {
            throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_INVALID_EMAIL, lang);
        }
        return email;
    }

    static String phone(String countryCode, String raw, String lang) {
        String number = PhoneNumbers.normalise(countryCode, raw);
        if (number == null) {
            throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_INVALID_MOBILE_NUMBER, lang);
        }
        return number;
    }

    private static boolean isValidMail(String email) {
        String regex = "^[\\w-_\\.+]*[\\w-_\\.]\\@([\\w]+\\.)+[\\w]+[\\w]$";
        return !email.startsWith(".") && !email.contains("..") && !email.contains(".@") && email.matches(regex);
    }

    public static String getInvalidPasswordMessage(String password) {
        if (password == null || password.isBlank()) {
            return ErrorCode.ERROR_PASSWORD_IS_REQUIRED;
        }

        if (password.contains(" ")) {
            return ErrorCode.ERROR_PASSWORD_SHOULD_NOT_CONTAIN_WHITE_SPACE;
        }

        if (password.length() <= 7 || password.length() > 16) {
            return ErrorCode.ERROR_PASSWORD_MUST_HAVE_MINIMUM_OF_8_CHARACTERS_AND_MAXIMUM_OF_16_CHARACTERS;
        }

        Pattern specialAndDigitPattern = Pattern.compile("^(?=.*[a-zA-Z])(?=.*[A-Z])(?=.*\\d)(?=.*[\\W]).{8,}$");
        boolean isMatched = specialAndDigitPattern.matcher(password).matches();

        if (!isMatched) {
            return ErrorCode.ERROR_PASSWORD_MUST_HAVE_A_DIGIT_A_SPECIAL_CHARACTER_AND_AN_ALPHABET;
        }

        return null;
    }

    static String newToken(SecureRandom random) {
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    static String hashToken(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
