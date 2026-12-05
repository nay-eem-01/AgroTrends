package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;

public record StaffGuideSummary(@NotNull long id, @NotNull String slug, @NotNull String title,
    Long publishedRevisionId, @NotNull boolean hasDraft) {}
