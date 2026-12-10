package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.enums.GuideLanguage;
import jakarta.validation.constraints.NotNull;

/** Labels from the revision the grower read. IDs for unavailable destinations are omitted from the link. */
public record QuestionGuideSource(@NotNull String guideTitle, @NotNull String stepTitle,
                                  @NotNull GuideLanguage language, String guideSlug, Long stepId) {}
