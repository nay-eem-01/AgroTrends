package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record GroupList(@NotNull List<GroupSummary> groups) {}
