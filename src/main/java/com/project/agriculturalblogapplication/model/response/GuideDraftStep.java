package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;

public record GuideDraftStep(@NotNull String title, @NotNull String body) {}
