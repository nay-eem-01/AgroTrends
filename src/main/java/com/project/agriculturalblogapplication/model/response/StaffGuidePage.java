package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record StaffGuidePage(@NotNull List<StaffGuideSummary> content, @NotNull int number, @NotNull boolean last) {}
