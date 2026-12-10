package com.project.agriculturalblogapplication.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "ImportPlan")
public class ImportGrowPlanRequest {
    @NotNull
    private UUID guestPlanId;

    @NotNull
    @Positive
    private Long guideId;

    @NotNull
    @Positive
    private Long revisionId;

    @NotNull
    @Size(max = 50)
    private Set<@NotNull @Positive Long> completedStepIds;
}
