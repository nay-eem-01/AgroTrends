package com.project.agriculturalblogapplication.model.response;

import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.StepInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record GuideDraft(@NotNull @Valid GuideFields fields,
    @NotEmpty @Size(max = 50) List<@NotNull @Valid StepInput> steps) {}
