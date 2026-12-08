package com.project.agriculturalblogapplication.controllers;

import com.project.agriculturalblogapplication.model.request.CreateGrowGuideRequest;
import com.project.agriculturalblogapplication.model.request.PublishGrowGuideRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowGuideDraftRequest;
import com.project.agriculturalblogapplication.model.response.GuideDraft;
import com.project.agriculturalblogapplication.model.response.StaffGuide;
import com.project.agriculturalblogapplication.model.response.StaffGuidePage;
import com.project.agriculturalblogapplication.config.CommonApiResponses;
import com.project.agriculturalblogapplication.model.response.HttpResponse;
import com.project.agriculturalblogapplication.service.GrowGuideService;
import com.project.agriculturalblogapplication.util.CommonUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_PAGE_NO;
import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_PAGE_SIZE;

@RestController
@RequestMapping("/api/admin/grow-guides")
@Tag(name = "Grow guide editorial")
@SecurityRequirement(name = "jwtToken")
@PreAuthorize("hasAuthority('GROW_GUIDES_EDIT')")
@CommonApiResponses
@RequiredArgsConstructor
public class AdminGrowGuideController {

    private final GrowGuideService guides;

    @GetMapping
    @Operation(operationId = "listStaffGrowGuides", summary = "List guides and editorial status")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuidePage.class)))
    public ResponseEntity<HttpResponse> list(@RequestParam(defaultValue = DEFAULT_PAGE_NO) int pageNo,
                                             @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int pageSize) {
        return HttpResponse.getResponseEntity(true, "Guides loaded.",
                guides.staffGuides(CommonUtils.clampedPageable(pageNo, pageSize, Sort.unsorted())));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getStaffGrowGuide", summary = "Read a draft and revision history")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> get(@PathVariable long id) {
        return response("Guide loaded.", guides.staffGuide(id));
    }

    @GetMapping("/{id}/revisions/{revisionId}")
    @Operation(operationId = "getStaffGrowGuideRevision", summary = "Read a revision to start a new draft")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = GuideDraft.class)))
    public ResponseEntity<HttpResponse> revision(@PathVariable long id, @PathVariable long revisionId) {
        return HttpResponse.getResponseEntity(true, "Revision loaded.", guides.editRevision(id, revisionId));
    }

    @PostMapping
    @Operation(operationId = "createGrowGuideDraft", summary = "Create a guide with its first draft")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> create(@Valid @RequestBody CreateGrowGuideRequest request) {
        return response("Draft saved.", guides.createDraft(request));
    }

    @PutMapping("/{id}/draft")
    @Operation(operationId = "saveGrowGuideDraft", summary = "Save a guide draft")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> save(@PathVariable long id, @Valid @RequestBody SaveGrowGuideDraftRequest draft) {
        return response("Draft saved.", guides.saveDraft(id, draft));
    }

    @PostMapping("/{id}/publish")
    @Operation(operationId = "publishGrowGuide", summary = "Publish the saved draft as an immutable revision")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> publish(@PathVariable long id, @Valid @RequestBody PublishGrowGuideRequest request) {
        return response("Guide published.", guides.publish(id, request.getDraftVersion()));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "deleteGrowGuide", summary = "Delete a guide from the dashboard and public catalog")
    public ResponseEntity<HttpResponse> delete(@PathVariable long id) {
        guides.delete(id);
        return HttpResponse.getResponseEntity(true, "Guide deleted.");
    }

    @PostMapping("/{id}/unpublish")
    @Operation(operationId = "unpublishGrowGuide", summary = "Remove a guide from the public catalog")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> unpublish(@PathVariable long id) {
        return response("Guide unpublished.", guides.unpublish(id));
    }

    @PostMapping("/{id}/revisions/{revisionId}/withdraw")
    @Operation(operationId = "withdrawGrowGuideRevision", summary = "Withdraw a revision from all checklists for safety")
    @ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = StaffGuide.class)))
    public ResponseEntity<HttpResponse> withdraw(@PathVariable long id, @PathVariable long revisionId) {
        return response("Guide revision withdrawn.", guides.withdraw(id, revisionId));
    }

    private static ResponseEntity<HttpResponse> response(String message, StaffGuide guide) {
        return HttpResponse.getResponseEntity(true, message, guide);
    }
}
