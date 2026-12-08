package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.model.GuideFields;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record GuideDraft(@NotNull GuideFields fields, @NotNull List<GuideDraftStep> steps) {}
