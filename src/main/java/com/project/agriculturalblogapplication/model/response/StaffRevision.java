package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;

public record StaffRevision(@NotNull long id, @NotNull int version, @NotNull String title,
    @NotNull boolean withdrawn) {}
