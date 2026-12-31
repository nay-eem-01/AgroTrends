package com.project.agriculturalblogapplication.identity.internal.model;

import com.project.agriculturalblogapplication.identity.internal.entities.Account;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        Long id,
        String name,
        String email,
        String mobileNumber,
        Set<String> roles,
        boolean mustChangePassword,
        Instant createdAt,
        Long authorId,
        boolean hasPassword,
        boolean emailVerified,
        boolean phoneVerified
) {

    public static UserResponse from(Account account) {
        return new UserResponse(account.getId(), account.getName(), account.getEmail(), account.getMobileNumber(),
                Set.copyOf(account.getRoles()), false, account.getCreationDate(), account.getId(),
                account.getPasswordHash() != null, account.getEmailVerifiedAt() != null,
                account.getPhoneVerifiedAt() != null);
    }
}
