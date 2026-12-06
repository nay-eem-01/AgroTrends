package com.project.agriculturalblogapplication.model;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideLanguage;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

public record GuideFields(
        @NotNull GuideLanguage language, @NotNull GuideKind kind, @NotNull GuideGroup group,
        @NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 500) String summary,
        @Size(max = 3000) String overview,
        @NotNull @Size(max = 30) List<@NotBlank @Size(max = 120) String> aliases,
        @NotNull Set<@NotNull GuideSetup> setups,
        @Size(max = 200) String light, @Size(max = 200) String season, @Size(max = 200) String experience,
        @NotNull @Size(max = 30) List<@NotBlank @Size(max = 300) String> materials,
        @NotNull @Size(max = 30) List<@NotBlank @Size(max = 300) String> care,
        @Size(max = 300) String harvest, @Size(max = 300) String flowering,
        @NotNull @Size(max = 12) List<@NotNull @Valid GuideLink> links,
        @NotNull @Size(max = 12) List<@NotNull @Valid GuideLink> sources,
        @Size(max = 500) String reviewNote) {}
