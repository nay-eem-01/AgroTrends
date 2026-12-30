package com.project.agriculturalblogapplication.identity.internal.entities;

import com.project.agriculturalblogapplication.common.model.AuditModel;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "identity_account")
@Getter
@Setter
@NoArgsConstructor
public class Account extends AuditModel<String> {

    private String name;
    private String preferredLang;
    private String email;
    private String mobileNumber;
    private String passwordHash;
    private String googleSubject;
    private Instant emailVerifiedAt;
    private Instant phoneVerifiedAt;
    private String emailTokenHash;
    private Instant emailExpiresAt;
    private String phoneCodeHash;
    private Instant phoneExpiresAt;
    private int failedAttempts;

    @ElementCollection
    @CollectionTable(name = "identity_grant", joinColumns = @JoinColumn(name = "account_id"))
    @Column(name = "role_name")
    private Set<String> roles = new HashSet<>();
}
