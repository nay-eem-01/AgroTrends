package com.project.agriculturalblogapplication.model;

import java.util.List;

public record GuideDraftContent(GuideFields fields, List<StepInput> steps) {}
