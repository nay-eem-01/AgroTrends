package com.project.agriculturalblogapplication.identity.internal.model;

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
}
