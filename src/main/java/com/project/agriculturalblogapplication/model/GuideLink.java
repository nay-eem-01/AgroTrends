package com.project.agriculturalblogapplication.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GuideLink(@NotBlank @Size(max = 200) String label,
    @NotBlank @Size(max = 1000) @Pattern(regexp = "(?i)^https?://[^\\s]+$") String url) {}
