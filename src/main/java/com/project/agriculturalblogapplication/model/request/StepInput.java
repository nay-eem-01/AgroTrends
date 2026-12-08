package com.project.agriculturalblogapplication.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StepInput(@NotBlank @Size(max = 180) String title, @NotBlank @Size(max = 3000) String body) {}
