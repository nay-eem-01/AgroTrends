package com.project.agriculturalblogapplication.controllers;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import com.project.agriculturalblogapplication.model.request.ImportGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.UpdateGrowPlanStepRequest;
import com.project.agriculturalblogapplication.model.response.GroupList;
import com.project.agriculturalblogapplication.model.response.GrowGuidePage;
import com.project.agriculturalblogapplication.model.response.GrowPlanPage;
import com.project.agriculturalblogapplication.model.response.GuideAvailability;
import com.project.agriculturalblogapplication.model.response.GuideDetail;
import com.project.agriculturalblogapplication.model.response.GuideSummary;
import com.project.agriculturalblogapplication.model.response.ImportResult;
import com.project.agriculturalblogapplication.model.response.PlanDetail;
import com.project.agriculturalblogapplication.model.response.PlanSummary;
import com.project.agriculturalblogapplication.config.CommonApiResponses;
import com.project.agriculturalblogapplication.model.response.HttpResponse;
import com.project.agriculturalblogapplication.security.service.AuthorizationService;
import com.project.agriculturalblogapplication.service.GrowGuideService;
import com.project.agriculturalblogapplication.util.CommonUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_LANGUAGE_CODE;
import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_PAGE_NO;
import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_PAGE_SIZE;

@RestController
@RequestMapping("/api")
@Tag(name = "Grow guides")
@CommonApiResponses
@RequiredArgsConstructor
public class GrowGuideController {

    private final GrowGuideService guides;
    private final AuthorizationService authorization;

    @GetMapping("/grow-guides")
    @Operation(operationId = "listGrowGuides", summary = "List published growing guides", description = "Payload is a page of GuideSummary.")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GrowGuidePage.class)))
    public ResponseEntity<HttpResponse> guides(@RequestParam(required = false) GuideKind kind,
                                               @RequestParam(required = false) GuideGroup group,
                                               @RequestParam(required = false) GuideSetup setup,
                                               @RequestParam(required = false) @Size(max = 120) String q,
                                               @RequestParam(defaultValue = DEFAULT_PAGE_NO) int pageNo,
                                               @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int pageSize) {
        return HttpResponse.getResponseEntity(true, "Grow guides loaded.",
                guides.guides(kind, group, setup, q, CommonUtils.clampedPageable(pageNo, pageSize, Sort.unsorted())));
    }

    @GetMapping("/grow-guides/{slug}")
    @Operation(operationId = "getGrowGuide", summary = "Read a published guide, or the available revision containing a linked step")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GuideDetail.class)))
    public ResponseEntity<HttpResponse> guide(@PathVariable String slug, @RequestParam(required = false) Long stepId) {
        return HttpResponse.getResponseEntity(true, "Grow guide loaded.", guides.guide(slug, stepId));
    }

    @GetMapping("/grow-guide-groups")
    @Operation(operationId = "listPublishedGrowGuideGroups", summary = "List guide groups with published content")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GroupList.class)))
    public ResponseEntity<HttpResponse> groups() {
        return HttpResponse.getResponseEntity(true, "Guide groups loaded.", new GroupList(guides.groups()));
    }

    @GetMapping("/grow-guides/{slug}/availability")
    @Operation(operationId = "getGrowGuideAvailability", summary = "Check whether a saved guest revision can be resumed")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GuideAvailability.class)))
    public ResponseEntity<HttpResponse> availability(@PathVariable String slug, @RequestParam long revisionId) {
        return HttpResponse.getResponseEntity(true, "Guide availability checked.",
                new GuideAvailability(guides.available(slug, revisionId)));
    }

    @GetMapping("/me/plans")
    @Operation(operationId = "listGrowPlans", summary = "List your growing plans", description = "Payload is a page of PlanSummary.",
            security = @SecurityRequirement(name = "jwtToken"))
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GrowPlanPage.class)))
    public ResponseEntity<HttpResponse> plans(@RequestParam(defaultValue = DEFAULT_PAGE_NO) int pageNo,
                                              @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int pageSize,
                                              @RequestParam(defaultValue = DEFAULT_LANGUAGE_CODE) String lang) {
        return HttpResponse.getResponseEntity(true, "Plans loaded.",
                guides.plans(authorization.currentUserId(lang),
                        CommonUtils.clampedPageable(pageNo, pageSize, Sort.unsorted())));
    }

    @PostMapping("/me/plans")
    @Operation(operationId = "saveGrowPlan", summary = "Save a published guide revision as a new plan",
            security = @SecurityRequirement(name = "jwtToken"))
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = PlanDetail.class)))
    public ResponseEntity<HttpResponse> save(@Valid @RequestBody SaveGrowPlanRequest request,
                                             @RequestParam(defaultValue = DEFAULT_LANGUAGE_CODE) String lang) {
        return HttpResponse.getResponseEntity(true, "Plan saved.", guides.save(authorization.currentUserId(lang), request));
    }

    @PostMapping("/me/plans/import")
    @Operation(operationId = "importGrowPlan", summary = "Import a selected guest checklist into your account",
            security = @SecurityRequirement(name = "jwtToken"))
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = ImportResult.class)))
    public ResponseEntity<HttpResponse> importPlan(@Valid @RequestBody ImportGrowPlanRequest request,
                                                  @RequestParam(defaultValue = DEFAULT_LANGUAGE_CODE) String lang) {
        return HttpResponse.getResponseEntity(true, "Plan imported.", guides.importPlan(authorization.currentUserId(lang), request));
    }

    @GetMapping("/me/plans/{id}")
    @Operation(operationId = "getGrowPlan", summary = "Read one of your plans", security = @SecurityRequirement(name = "jwtToken"))
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = PlanDetail.class)))
    public ResponseEntity<HttpResponse> plan(@PathVariable long id,
                                             @RequestParam(defaultValue = DEFAULT_LANGUAGE_CODE) String lang) {
        return HttpResponse.getResponseEntity(true, "Plan loaded.", guides.plan(authorization.currentUserId(lang), id));
    }

    @PutMapping("/me/plans/{id}/steps/{step}")
    @Operation(operationId = "setGrowPlanStep", summary = "Set completion for a step in your pinned revision",
            security = @SecurityRequirement(name = "jwtToken"))
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = PlanDetail.class)))
    public ResponseEntity<HttpResponse> complete(@PathVariable long id, @PathVariable long step,
                                                 @Valid @RequestBody UpdateGrowPlanStepRequest request,
                                                 @RequestParam(defaultValue = DEFAULT_LANGUAGE_CODE) String lang) {
        return HttpResponse.getResponseEntity(true, "Progress saved.",
                guides.complete(authorization.currentUserId(lang), id, step, request.getCompleted()));
    }
}
