package com.project.agriculturalblogapplication.identity.internal.entities;

import com.project.agriculturalblogapplication.common.model.AuditModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "identity_session")
@Getter
@Setter
@NoArgsConstructor
public class UserSession extends AuditModel<String> {

    @Column(nullable = false, updatable = false)
    private Long accountId;
    private String refreshTokenHash;
    private Instant expiresAt;
    private Instant revokedAt;
}
