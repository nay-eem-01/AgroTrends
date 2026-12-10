package com.project.agriculturalblogapplication.model;

import java.util.List;

public record GuideDraftContent(GuideFields fields, List<Step> steps) {

    public record Step(String title, String body, GuideStepDetails details) {}
}
