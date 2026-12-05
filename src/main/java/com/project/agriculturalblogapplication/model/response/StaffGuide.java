package com.project.agriculturalblogapplication.model.response;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record StaffGuide(@NotNull long id, @NotNull String slug, Long publishedRevisionId, @NotNull long draftVersion, GuideDraft draft,
    @NotNull List<StaffRevision> revisions) {}
