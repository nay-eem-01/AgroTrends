package com.project.agriculturalblogapplication.guides;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class GrowGuideModels {

    private GrowGuideModels() {}

    public enum Language { BN, EN }
    public enum Kind { PLANT, SETUP, PROBLEM }

    public enum GuideGroup {
        VEGETABLE(Kind.PLANT), LEAFY_GREEN(Kind.PLANT), HERB(Kind.PLANT), ROOT_CROP(Kind.PLANT),
        CLIMBER(Kind.PLANT), FRUIT(Kind.PLANT), FLOWER(Kind.PLANT), ORNAMENTAL(Kind.PLANT), MICROGREEN(Kind.PLANT),
        SUNLIGHT_SPACE(Kind.SETUP), CONTAINER_SOIL(Kind.SETUP), SEASONAL_CARE(Kind.SETUP),
        LEAVES(Kind.PROBLEM), FLOWERING(Kind.PROBLEM), PESTS(Kind.PROBLEM), WEATHER(Kind.PROBLEM);

        public final Kind kind;

        GuideGroup(Kind kind) {
            this.kind = kind;
        }
    }

    public enum Setup { ROOFTOP, BALCONY, SMALL_PLOT }

    public record GuideFields(
            @NotNull Language language, @NotNull Kind kind, @NotNull GuideGroup group,
            @NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 500) String summary,
            @Size(max = 3000) String overview,
            @NotNull @Size(max = 30) List<@NotBlank @Size(max = 120) String> aliases,
            @NotNull Set<@NotNull Setup> setups,
            @Size(max = 200) String light, @Size(max = 200) String season, @Size(max = 200) String experience,
            @NotNull @Size(max = 30) List<@NotBlank @Size(max = 300) String> materials,
            @NotNull @Size(max = 30) List<@NotBlank @Size(max = 300) String> care,
            @Size(max = 300) String harvest, @Size(max = 300) String flowering,
            @NotNull @Size(max = 12) List<@NotNull @Valid GuideLink> links,
            @NotNull @Size(max = 12) List<@NotNull @Valid GuideLink> sources,
            @Size(max = 500) String reviewNote) {}

    public record GuideLink(@NotBlank @Size(max = 200) String label,
                            @NotBlank @Size(max = 1000) @Pattern(regexp = "(?i)^https?://[^\\s]+$") String url) {}

    public record StepInput(@NotBlank @Size(max = 180) String title, @NotBlank @Size(max = 3000) String body) {}

    public record GuideDraft(@NotNull @Valid GuideFields fields,
                             @NotEmpty @Size(max = 50) List<@NotNull @Valid StepInput> steps) {}

    public record CreateGuide(@NotBlank @Size(max = 100) @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") String slug,
                              @NotNull @Valid GuideDraft draft) {}

    public record GuideSummary(@NotNull long id, @NotNull String slug, @NotNull String title,
                               @NotNull Language language, @NotNull Kind kind, @NotNull GuideGroup group,
                               @NotNull String summary, @NotNull Set<Setup> setups) {}

    public record GroupSummary(@NotNull Kind kind, @NotNull GuideGroup group) {}
    public record GroupList(@NotNull List<GroupSummary> groups) {}

    public record GuideDetail(@NotNull GuideSummary guide, @NotNull long revisionId, @NotNull int version,
                              @NotNull GuideFields content, @NotNull List<GuideStep> steps) {}

    public record GuideStep(@NotNull long id, @NotNull String title, @NotNull String body) {}

    public record StaffGuideSummary(@NotNull long id, @NotNull String slug, @NotNull String title,
                                    Long publishedRevisionId, @NotNull boolean hasDraft) {}

    public record StaffGuide(@NotNull long id, @NotNull String slug, Long publishedRevisionId, @NotNull long draftVersion, GuideDraft draft,
                             @NotNull List<StaffRevision> revisions) {}

    public record StaffRevision(@NotNull long id, @NotNull int version, @NotNull String title,
                                @NotNull boolean withdrawn) {}

    public record PublishGuide(@NotNull @Positive Long draftVersion) {}

    public record GuideAvailability(@NotNull boolean available) {}

    public record PlanSummary(@NotNull long id, @NotNull String name, @NotNull String guideTitle,
                              @NotNull int completedCount, @NotNull int stepCount, @NotNull boolean available) {}

    public record PlanDetail(@NotNull long id, @NotNull String name, @NotNull GuideDetail guide,
                             @NotNull List<Long> completedSteps) {}

    public record SavePlan(@NotBlank @Size(max = 100) @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") String slug,
                           @NotNull @Positive Integer version, @NotNull UUID requestKey,
                           @Size(max = 120) String name) {}

    public record ImportPlan(@NotNull UUID guestPlanId, @NotNull @Positive Long guideId,
                             @NotNull @Positive Long revisionId, @NotNull @Size(max = 50)
                             Set<@NotNull @Positive Long> completedStepIds) {}

    public record ImportResult(@NotNull long planId) {}
    public record UpdateStep(@NotNull Boolean completed) {}

    // The payload is Spring's Page JSON; these concrete types preserve the item types in OpenAPI.
    @Schema(name = "GrowGuidePage")
    public record GrowGuidePage(@NotNull List<GuideSummary> content, @NotNull int number, @NotNull boolean last) {}
    @Schema(name = "GrowPlanPage")
    public record GrowPlanPage(@NotNull List<PlanSummary> content, @NotNull int number, @NotNull boolean last) {}

    public record StaffGuidePage(@NotNull List<StaffGuideSummary> content, @NotNull int number, @NotNull boolean last) {
        public StaffGuidePage(Page<StaffGuideSummary> page) {
            this(page.getContent(), page.getNumber(), page.isLast());
        }
    }
}
