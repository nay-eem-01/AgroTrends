package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PlanDetail(@NotNull long id, @NotNull String name, @NotNull GuideDetail guide,
    @NotNull List<Long> completedSteps) {}
