package com.project.agriculturalblogapplication.guides;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class GrowGuideModels {

    private GrowGuideModels() {}

    public enum Category { VEGETABLE, HERB, FLOWER, FRUIT }

    public record GuideSummary(@NotNull String slug, @NotNull String title, @NotNull Category category,
                               @NotNull String summary) {}

    public record GuideDetail(@NotNull GuideSummary guide, @NotNull int version, @NotNull GuideContent content) {}

    public record GuideContent(@NotNull String overview, @NotNull String sunlight, @NotNull String container,
                               @NotNull String watering, @NotNull String season, @NotNull List<GuideStep> steps) {}

    public record GuideStep(@NotNull String title, @NotNull String body) {}

    public record PlanSummary(@NotNull long id, @NotNull String name, @NotNull String guideTitle,
                              @NotNull int completedCount, @NotNull int stepCount) {}

    public record PlanDetail(@NotNull long id, @NotNull String name, @NotNull GuideDetail guide,
                             @NotNull List<Integer> completedSteps) {}

    public record SavePlan(@NotBlank @Size(max = 100) @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") String slug,
                           @NotNull @Positive Integer version, @NotNull UUID requestKey,
                           @Size(max = 120) String name) {}

    public record UpdateStep(@NotNull Boolean completed) {}
}
