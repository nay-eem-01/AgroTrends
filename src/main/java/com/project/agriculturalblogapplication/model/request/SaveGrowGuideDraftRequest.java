package com.project.agriculturalblogapplication.model.request;

import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.StepInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SaveGrowGuideDraftRequest {
    @NotNull
    @Valid
    private GuideFields fields;

    @NotEmpty
    @Size(max = 50)
    private List<@NotNull @Valid StepInput> steps;

    @Positive
    private Long draftVersion;
}
