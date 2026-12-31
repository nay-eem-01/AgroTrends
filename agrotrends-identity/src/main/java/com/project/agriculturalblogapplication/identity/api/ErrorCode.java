package com.project.agriculturalblogapplication.identity.api;

public final class ErrorCode {

    private ErrorCode() {}

    public static final String ERROR_INVALID_EMAIL = "Invalid email.";
    public static final String ERROR_PASSWORD_IS_REQUIRED = "Password is required.";
    public static final String ERROR_MOBILE_NUMBER_ALREADY_EXISTS = "User already exists with this mobile number. Please try with different mobile number.";
    public static final String ERROR_INVALID_CREDENTIALS = "Invalid e-mail, phone number or password.";
    public static final String ERROR_AUTHENTICATION_REQUIRED = "Please sign in.";
    public static final String ERROR_ACCESS_DENIED = "You don't have permission.";
    public static final String ERROR_INVALID_GOOGLE_TOKEN = "Invalid Google sign-in credentials.";
    public static final String ERROR_GOOGLE_SIGN_IN_DISABLED = "Google sign-in is temporarily unavailable.";
    public static final String ERROR_GOOGLE_EMAIL_PROOF_REQUIRED = "Verify your e-mail and sign in with your AgroTrends account before linking Google.";
    public static final String ERROR_INVALID_TOKEN = "Invalid token.";
    public static final String ERROR_TOKEN_IS_REQUIRED = "Token is required.";
    public static final String ERROR_FIRST_NAME_IS_REQUIRED = "First name is required";
    public static final String ERROR_PASSWORD_SHOULD_NOT_CONTAIN_WHITE_SPACE = "Password should not contain white spaces.";
    public static final String ERROR_PASSWORD_MUST_HAVE_MINIMUM_OF_8_CHARACTERS_AND_MAXIMUM_OF_16_CHARACTERS = "Password must have minimum of 8 characters and maximum of 16 characters long.";
    public static final String ERROR_PASSWORD_MUST_HAVE_A_DIGIT_A_SPECIAL_CHARACTER_AND_AN_ALPHABET = "Password must have a digit, a special character and a capital letter and a small letter.";
    public static final String ERROR_MOBILE_NUMBER_IS_REQUIRED = "Mobile number is required.";
    public static final String ERROR_EMAIL_IS_REQUIRED = "Email is required.";
    public static final String ERROR_USER_ALREADY_EXISTS_WITH_EMAIL = "User already exists with email.";
    public static final String ERROR_INVALID_MOBILE_NUMBER = "Invalid mobile number.";
    public static final String ERROR_CODE_IS_REQUIRED = "Code is required.";
    public static final String ERROR_INVALID_OR_EXPIRED_CODE = "This code is wrong or has expired. Ask for a new one.";
    public static final String ERROR_TOO_MANY_ATTEMPTS = "Too many attempts. Please try again later.";
    public static final String ERROR_INVALID_OR_EXPIRED_LINK = "This link is invalid or has expired.";
    public static final String ERROR_INVALID_REQUEST = "Invalid request.";
    public static final String ERROR_MAIL_UNAVAILABLE = "Email verification is temporarily unavailable.";
    public static final String ERROR_CONTACT_EXISTS = "This contact is already registered.";
}
