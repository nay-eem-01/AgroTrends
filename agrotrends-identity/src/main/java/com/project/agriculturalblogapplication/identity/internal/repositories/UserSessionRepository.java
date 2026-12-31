package com.project.agriculturalblogapplication.identity.internal.repositories;

import com.project.agriculturalblogapplication.identity.internal.entities.UserSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserSession> findByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserSession> findByIdAndAccountIdAndRevokedAtIsNull(Long id, Long accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<UserSession> findAllByAccountIdAndRevokedAtIsNullOrderById(Long accountId);

    boolean existsByIdAndAccountIdAndRevokedAtIsNullAndExpiresAtAfter(Long id, Long accountId, Instant now);
}
