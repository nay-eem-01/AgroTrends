package com.project.agriculturalblogapplication.identity.internal.service;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.internal.entities.UserSession;
import com.project.agriculturalblogapplication.identity.internal.repositories.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class UserSessionService {

    private static final Duration REFRESH_LIFETIME = Duration.ofDays(10);
    private static final int REFRESH_TOKEN_LENGTH = 43;

    private final UserSessionRepository sessions;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public IssuedSession open(long accountId) {
        UserSession session = new UserSession();
        session.setAccountId(accountId);
        String token = issueRefreshToken(session, Instant.now());
        sessions.save(session);
        return issuedSession(session, token);
    }

    @Transactional
    public IssuedSession rotate(String refreshToken, String lang) {
        if (refreshToken == null || refreshToken.length() != REFRESH_TOKEN_LENGTH) {
            throw invalidToken(lang);
        }
        UserSession session = sessions.findByRefreshTokenHash(CommonUtils.hashToken(refreshToken))
                .orElseThrow(() -> invalidToken(lang));
        Instant now = Instant.now();
        if (!session.getExpiresAt().isAfter(now)) {
            throw invalidToken(lang);
        }
        return issuedSession(session, issueRefreshToken(session, now));
    }

    @Transactional
    public void revoke(long accountId, long sessionId) {
        sessions.findByIdAndAccountIdAndRevokedAtIsNull(sessionId, accountId).ifPresent(this::revoke);
    }

    @Transactional
    public void revokeAll(long accountId) {
        sessions.findAllByAccountIdAndRevokedAtIsNullOrderById(accountId).forEach(this::revoke);
    }

    private void revoke(UserSession session) {
        session.setRefreshTokenHash(null);
        session.setRevokedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public boolean isActive(long accountId, long sessionId) {
        return sessions.existsByIdAndAccountIdAndRevokedAtIsNullAndExpiresAtAfter(sessionId, accountId, Instant.now());
    }

    private String issueRefreshToken(UserSession session, Instant now) {
        String token = CommonUtils.newToken(random);
        session.setRefreshTokenHash(CommonUtils.hashToken(token));
        session.setExpiresAt(now.plus(REFRESH_LIFETIME));
        return token;
    }

    private IssuedSession issuedSession(UserSession session, String token) {
        return new IssuedSession(session.getId(), session.getAccountId(), token, session.getExpiresAt());
    }

    private ApplicationException invalidToken(String lang) {
        return new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_INVALID_TOKEN, lang);
    }

    public record IssuedSession(long id, long accountId, String refreshToken, Instant expiresAt) {
        @Override
        public String toString() {
            return "IssuedSession[id=" + id + ", accountId=" + accountId + ", expiresAt=" + expiresAt + "]";
        }
    }
}
