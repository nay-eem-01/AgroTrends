package com.project.agriculturalblogapplication.identity.internal.controllers;

import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import com.project.agriculturalblogapplication.identity.internal.model.EmailRequest;
import com.project.agriculturalblogapplication.identity.internal.model.PhoneRequest;
import com.project.agriculturalblogapplication.identity.internal.model.SignUpRequest;
import com.project.agriculturalblogapplication.identity.internal.model.UserResponse;
import com.project.agriculturalblogapplication.identity.internal.model.VerifyEmailRequest;
import com.project.agriculturalblogapplication.identity.internal.model.VerifyPhoneRequest;
import com.project.agriculturalblogapplication.identity.internal.service.RegistrationService;
import com.project.agriculturalblogapplication.identity.internal.service.VerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/auth", consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Registration")
class RegistrationController {

    private final RegistrationService registration;
    private final VerificationService verification;

    @Operation(summary = "Register a member without signing in")
    @PostMapping("/sign-up")
    ApiResponse<UserResponse> signUp(@Valid @RequestBody SignUpRequest request,
                                     @RequestParam(defaultValue = "en") String lang, HttpServletRequest http) {
        return new ApiResponse<>("OK", "Sign-up successful.",
                registration.signUp(request, lang, http.getRemoteAddr()), true);
    }

    @Operation(summary = "Confirm an email address with a single-use link")
    @PostMapping("/verify-email")
    ApiResponse<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                  @RequestParam(defaultValue = "en") String lang) {
        verification.verifyEmail(request.getToken(), lang);
        return new ApiResponse<>("OK", "Your e-mail address is confirmed.", null, true);
    }

    @Operation(summary = "Request a replacement email verification link")
    @PostMapping("/resend-verification")
    ApiResponse<Void> resendEmail(@Valid @RequestBody EmailRequest request,
                                  @RequestParam(defaultValue = "en") String lang, HttpServletRequest http) {
        verification.resendEmail(request.getEmail(), http.getRemoteAddr(), lang);
        return new ApiResponse<>("OK",
                "If an unconfirmed account exists for that e-mail, a new confirmation link has been sent.", null, true);
    }

    @Operation(summary = "Confirm a phone number with the six-digit SMS code")
    @PostMapping("/verify-phone")
    ApiResponse<Void> verifyPhone(@Valid @RequestBody VerifyPhoneRequest request,
                                  @RequestParam(defaultValue = "en") String lang, HttpServletRequest http) {
        verification.verifyPhone(request.getCountryCode(), request.getMobileNumber(), request.getCode(),
                http.getRemoteAddr(), lang);
        return new ApiResponse<>("OK", "Your mobile number is confirmed.", null, true);
    }

    @Operation(summary = "Request a replacement phone confirmation code")
    @PostMapping("/resend-phone-code")
    ApiResponse<Void> resendPhone(@Valid @RequestBody PhoneRequest request,
                                  @RequestParam(defaultValue = "en") String lang, HttpServletRequest http) {
        verification.resendPhone(request.getCountryCode(), request.getMobileNumber(), http.getRemoteAddr(), lang);
        return new ApiResponse<>("OK",
                "If an unconfirmed account exists for that number, a new code has been sent.", null, true);
    }
}
