package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record GrowGuidePage(@NotNull List<GuideSummary> content, @NotNull int number, @NotNull boolean last) {}
