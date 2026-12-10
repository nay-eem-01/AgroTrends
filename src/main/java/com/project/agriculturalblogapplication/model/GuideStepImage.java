package com.project.agriculturalblogapplication.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GuideStepImage(
        @NotBlank @Size(max = 1000) @Pattern(regexp = "(?i)^(https://[^\\s]+|/guide-media/[a-z0-9/-]+\\.(webp|png|jpg))$") String src,
        @NotBlank @Size(max = 250) String alt,
        @NotBlank @Size(max = 300) String caption,
        @NotBlank @Size(max = 200) String credit,
        @Size(max = 1000) @Pattern(regexp = "(?i)^https://[^\\s]+$") String creditUrl) {}
