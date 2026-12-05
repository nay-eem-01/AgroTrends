package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;

public record PlanSummary(@NotNull long id, @NotNull String name, @NotNull String guideTitle,
    @NotNull int completedCount, @NotNull int stepCount, @NotNull boolean available) {}
