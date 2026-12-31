package com.project.agriculturalblogapplication.identity.internal.auth;

import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService.IssuedSession;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Component
class AccessTokens {

    private static final String ACCESS = "access";
    private static final String TYPE = "type";
    private static final String SESSION_ID = "sid";
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    private final SecretKey key;
    private final JwtParser parser;

    AccessTokens(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32 || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes.");
        }
        key = Keys.hmacShaKeyFor(bytes);
        parser = Jwts.parser().verifyWith(key).require(TYPE, ACCESS).build();
    }

    String issue(IssuedSession session) {
        Instant now = Instant.now();
        return Jwts.builder().subject(Long.toString(session.accountId()))
                .id(UUID.randomUUID().toString()).claim(TYPE, ACCESS).claim(SESSION_ID, session.id())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plus(LIFETIME)))
                .signWith(key).compact();
    }

    Optional<AccessSession> read(String token) {
        try {
            var claims = parser.parseSignedClaims(token).getPayload();
            long accountId = Long.parseLong(claims.getSubject());
            Long sessionId = claims.get(SESSION_ID, Long.class);
            if (accountId <= 0 || sessionId == null || sessionId <= 0
                    || claims.getExpiration() == null || claims.getId() == null || claims.getId().isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new AccessSession(accountId, sessionId));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    record AccessSession(long accountId, long sessionId) {}
}
