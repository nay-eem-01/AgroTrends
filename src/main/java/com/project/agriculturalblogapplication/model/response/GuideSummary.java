package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideLanguage;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

public record GuideSummary(@NotNull long id, @NotNull String slug, @NotNull String title,
    @NotNull GuideLanguage language, @NotNull GuideKind kind, @NotNull GuideGroup group,
    @NotNull String summary, @NotNull Set<GuideSetup> setups) {}
