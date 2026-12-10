package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.model.GuideStepDetails;
import jakarta.validation.constraints.NotNull;

public record GuideStep(@NotNull long id, @NotNull String title, @NotNull String body, GuideStepDetails details) {}
