package com.project.agriculturalblogapplication.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record GuideStepDetails(@Valid GuideStepImage image, @Size(max = 200) String questionTitle,
                               @Size(max = 6) List<@NotBlank @Size(max = 250) String> questionPrompts) {}
