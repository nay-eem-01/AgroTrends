package com.project.agriculturalblogapplication.identity.internal.auth;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;

@Component
public class GoogleIdTokenVerifier {

    private static final String GOOGLE_KEYS = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final String clientId;
    private final JwtDecoder decoder;

    @Autowired
    public GoogleIdTokenVerifier(@Value("${app.google.client-id:}") String clientId) {
        this(clientId, NimbusJwtDecoder.withJwkSetUri(GOOGLE_KEYS).build());
    }

    GoogleIdTokenVerifier(String clientId, NimbusJwtDecoder decoder) {
        this.clientId = clientId;
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(), googleRules(clientId)));
        this.decoder = decoder;
    }

    public GoogleIdentity verify(String idToken, String lang) {
        if (!StringUtils.hasText(clientId)) {
            throw new ApplicationException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.ERROR_GOOGLE_SIGN_IN_DISABLED, lang);
        }
        try {
            Jwt jwt = decoder.decode(idToken);
            String subject = jwt.getSubject();
            String email = jwt.getClaimAsString("email");
            Object verified = jwt.getClaims().get("email_verified");
            if (!StringUtils.hasText(subject) || subject.length() > 255 || !StringUtils.hasText(email)
                    || email.length() > 254 || !(Boolean.TRUE.equals(verified) || "true".equals(verified))) {
                throw invalid(lang);
            }
            email = email.strip().toLowerCase(Locale.ROOT);
            boolean authoritative = email.endsWith("@gmail.com") || StringUtils.hasText(jwt.getClaimAsString("hd"));
            return new GoogleIdentity(subject, email, authoritative, jwt.getClaimAsString("name"));
        } catch (JwtException | IllegalArgumentException ex) {
            throw invalid(lang);
        }
    }

    private static OAuth2TokenValidator<Jwt> googleRules(String clientId) {
        return jwt -> {
            String issuer = jwt.getClaimAsString("iss");
            if (jwt.getExpiresAt() != null && issuer != null && GOOGLE_ISSUERS.contains(issuer)
                    && jwt.getAudience() != null && jwt.getAudience().contains(clientId)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        };
    }

    private ApplicationException invalid(String lang) {
        return new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_INVALID_GOOGLE_TOKEN, lang);
    }

    public record GoogleIdentity(String subject, String email, boolean authoritative, String name) {

        @Override
        public String toString() {
            return "GoogleIdentity[authoritative=" + authoritative + "]";
        }
    }
}
