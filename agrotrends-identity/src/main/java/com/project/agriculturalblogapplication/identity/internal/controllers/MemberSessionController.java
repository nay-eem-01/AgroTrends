package com.project.agriculturalblogapplication.identity.internal.controllers;

import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import com.project.agriculturalblogapplication.identity.api.MemberAuthentication.Member;
import com.project.agriculturalblogapplication.identity.internal.auth.GoogleIdTokenVerifier;
import com.project.agriculturalblogapplication.identity.internal.auth.GoogleSignInService;
import com.project.agriculturalblogapplication.identity.internal.auth.MemberSessionService;
import com.project.agriculturalblogapplication.identity.internal.auth.MemberSessionService.BrowserSession;
import com.project.agriculturalblogapplication.identity.internal.auth.MemberSessionService.WebTokenResponse;
import com.project.agriculturalblogapplication.identity.internal.model.GoogleSignInRequest;
import com.project.agriculturalblogapplication.identity.internal.model.SignInRequest;
import com.project.agriculturalblogapplication.identity.internal.model.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Member sessions")
class MemberSessionController {

    private static final String REFRESH_COOKIE = "agrotrends_refresh";

    private final MemberSessionService authentication;
    private final CsrfTokenRepository csrfTokens;
    private final GoogleIdTokenVerifier googleTokens;
    private final GoogleSignInService googleSignIn;

    @Operation(summary = "Get the CSRF token for the next authentication request")
    @GetMapping("/api/auth/csrf")
    ApiResponse<CsrfValue> csrf(CsrfToken token) {
        return ok("CSRF token issued.", new CsrfValue(token.getHeaderName(), token.getToken()));
    }

    @Operation(summary = "Sign in with a verified email address and password")
    @PostMapping(value = "/api/auth/sign-in", consumes = MediaType.APPLICATION_JSON_VALUE)
    ApiResponse<WebTokenResponse> signIn(@Valid @RequestBody SignInRequest request,
                                         @RequestParam(defaultValue = "en") String lang,
                                         HttpServletRequest http, HttpServletResponse response) {
        BrowserSession session = authentication.signIn(request, http.getRemoteAddr(), lang);
        return signedIn(session, http, response);
    }

    @Operation(summary = "Sign in or link an existing verified account with Google")
    @PostMapping(value = "/api/auth/google", consumes = MediaType.APPLICATION_JSON_VALUE)
    ApiResponse<WebTokenResponse> google(@Valid @RequestBody GoogleSignInRequest request,
                                         @AuthenticationPrincipal Member member,
                                         @RequestParam(defaultValue = "en") String lang,
                                         HttpServletRequest http, HttpServletResponse response) {
        var google = googleTokens.verify(request.getIdToken(), lang);
        return signedIn(googleSignIn.signIn(google, member, lang), http, response);
    }

    @Operation(summary = "Rotate the refresh cookie and issue a new access token")
    @PostMapping("/api/auth/refresh-token")
    ApiResponse<WebTokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
                                          @RequestParam(defaultValue = "en") String lang, HttpServletResponse response) {
        return issueCookie(authentication.refresh(refreshToken, lang), "Token refreshed successfully.", response);
    }

    @Operation(summary = "End the current session", security = @SecurityRequirement(name = "jwtToken"))
    @PostMapping("/api/auth/sign-out")
    ApiResponse<Void> signOut(@AuthenticationPrincipal Member member, HttpServletRequest request,
                              HttpServletResponse response) {
        authentication.signOut(member);
        addRefreshCookie(response, "", Duration.ZERO);
        csrfTokens.saveToken(null, request, response);
        return ok("You are signed out.", null);
    }

    @Operation(summary = "Get the signed-in account", security = @SecurityRequirement(name = "jwtToken"))
    @GetMapping("/api/user/me")
    ApiResponse<UserResponse> me(@AuthenticationPrincipal Member member, @RequestParam(defaultValue = "en") String lang) {
        return ok("User loaded successfully.", authentication.currentUser(member, lang));
    }

    private ApiResponse<WebTokenResponse> signedIn(BrowserSession session, HttpServletRequest request,
                                                 HttpServletResponse response) {
        csrfTokens.saveToken(null, request, response);
        return issueCookie(session, "Sign-in successful.", response);
    }

    private ApiResponse<WebTokenResponse> issueCookie(BrowserSession session, String message, HttpServletResponse response) {
        addRefreshCookie(response, session.session().refreshToken(),
                Duration.between(Instant.now(), session.session().expiresAt()));
        return ok(message, session.payload());
    }

    private void addRefreshCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(true).sameSite("Strict").path("/api/auth").maxAge(maxAge).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private <T> ApiResponse<T> ok(String message, T payload) {
        return new ApiResponse<>("OK", message, payload, true);
    }

    record CsrfValue(String headerName, String token) {

        @Override
        public String toString() {
            return "CsrfValue[headerName=" + headerName + "]";
        }
    }
}
