package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.model.GuideFields;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record GuideDetail(@NotNull GuideSummary guide, @NotNull long revisionId, @NotNull int version,
    @NotNull GuideFields content, @NotNull List<GuideStep> steps) {}
