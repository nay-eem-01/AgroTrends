package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import jakarta.validation.constraints.NotNull;

public record GroupSummary(@NotNull GuideKind kind, @NotNull GuideGroup group) {}
