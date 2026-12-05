package com.project.agriculturalblogapplication.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.agriculturalblogapplication.entities.GrowGuide;
import com.project.agriculturalblogapplication.entities.GrowGuideRevision;
import com.project.agriculturalblogapplication.entities.GrowGuideStep;
import com.project.agriculturalblogapplication.entities.GrowPlan;
import com.project.agriculturalblogapplication.entities.GrowPlanProgress;
import com.project.agriculturalblogapplication.entities.GrowPlanProgressId;
import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import com.project.agriculturalblogapplication.model.GuideDraftContent;
import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.StepInput;
import com.project.agriculturalblogapplication.model.request.CreateGrowGuideRequest;
import com.project.agriculturalblogapplication.model.request.ImportGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowGuideDraftRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowPlanRequest;
import com.project.agriculturalblogapplication.model.response.GroupSummary;
import com.project.agriculturalblogapplication.model.response.GuideDetail;
import com.project.agriculturalblogapplication.model.response.GuideDraft;
import com.project.agriculturalblogapplication.model.response.GuideStep;
import com.project.agriculturalblogapplication.model.response.GuideSummary;
import com.project.agriculturalblogapplication.model.response.ImportResult;
import com.project.agriculturalblogapplication.model.response.PlanDetail;
import com.project.agriculturalblogapplication.model.response.PlanSummary;
import com.project.agriculturalblogapplication.model.response.StaffGuide;
import com.project.agriculturalblogapplication.model.response.StaffGuideSummary;
import com.project.agriculturalblogapplication.model.response.StaffRevision;
import com.project.agriculturalblogapplication.repositories.GrowGuideRepository;
import com.project.agriculturalblogapplication.repositories.GrowGuideRevisionRepository;
import com.project.agriculturalblogapplication.repositories.GrowGuideStepRepository;
import com.project.agriculturalblogapplication.repositories.GrowPlanProgressRepository;
import com.project.agriculturalblogapplication.repositories.GrowPlanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static com.project.agriculturalblogapplication.constatnt.ErrorCode.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrowGuideService {

    private static final String UNAVAILABLE_GUIDE = "Unavailable guide";

    private final GrowGuideRepository guides;
    private final GrowGuideRevisionRepository revisions;
    private final GrowGuideStepRepository steps;
    private final GrowPlanRepository plans;
    private final GrowPlanProgressRepository progress;
    private final ObjectMapper json;

    public Page<GuideSummary> guides(GuideKind kind, GuideGroup group, GuideSetup setup, String query, Pageable page) {
        return revisions.findPublished(enumName(kind), enumName(group), enumName(setup), normalize(query), page)
                .map(row -> summary(row.getGuideId(), row.getSlug(), row.getFields()));
    }

    public List<GroupSummary> groups() {
        return revisions.findPublishedGroups().stream()
                .map(row -> new GroupSummary(GuideKind.valueOf(row.getKind()), GuideGroup.valueOf(row.getGuideGroup())))
                .toList();
    }

    public GuideDetail guide(String slug) {
        return detail(revisions.findPublishedBySlug(slug).orElseThrow(GrowGuideService::guideNotFound));
    }

    public boolean available(String slug, long revisionId) {
        return revisions.existsByGuideSlugAndIdAndGuidePublishedRevisionIdIsNotNullAndWithdrawnAtIsNull(slug, revisionId);
    }

    public Page<PlanSummary> plans(long owner, Pageable page) {
        return plans.findSummariesByOwner(owner, page)
                .map(row -> row.getAvailable()
                        ? new PlanSummary(row.getId(), row.getName(), row.getTitle(), row.getCompletedCount(), row.getStepCount(), true)
                        : new PlanSummary(row.getId(), UNAVAILABLE_GUIDE, UNAVAILABLE_GUIDE, 0, 0, false));
    }

    public PlanDetail plan(long owner, long planId) {
        return planDetail(plans.findByOwnerIdAndId(owner, planId).orElseThrow(GrowGuideService::planNotFound));
    }

    @Transactional
    public PlanDetail save(long owner, SaveGrowPlanRequest request) {
        var existing = plans.findByOwnerIdAndRequestKey(owner, request.getRequestKey());
        if (existing.isPresent()) {
            return saved(existing.get(), request);
        }
        var revision = guides.findForReadBySlugAndPublishedRevisionIdIsNotNull(request.getSlug())
                .flatMap(guide -> revisions.findForReadByGuideIdAndVersionAndWithdrawnAtIsNull(
                        guide.getId(), request.getVersion()))
                .orElseThrow(GrowGuideService::guideNotFound);
        plans.insertIfAbsent(owner, revision.getId(), request.getRequestKey(), planName(request, revision), null);
        return saved(findPlanByKey(owner, request.getRequestKey()), request);
    }

    @Transactional
    public ImportResult importPlan(long owner, ImportGrowPlanRequest request) {
        var existing = plans.findByOwnerIdAndRequestKey(owner, request.getGuestPlanId());
        List<Long> importedSteps = request.getCompletedStepIds().stream().sorted().toList();
        if (existing.isPresent()) {
            return imported(existing.get(), request, importedSteps);
        }
        var revision = guides.findForReadByIdAndPublishedRevisionIdIsNotNull(request.getGuideId())
                .flatMap(guide -> revisions.findForReadByGuideIdAndIdAndWithdrawnAtIsNull(
                        guide.getId(), request.getRevisionId()))
                .orElseThrow(GrowGuideService::guideNotFound);
        validateSteps(steps.findByRevisionIdOrderByPosition(revision.getId()).stream()
                .map(GrowGuideStep::getId).toList(), request.getCompletedStepIds());
        int created = plans.insertIfAbsent(owner, revision.getId(), request.getGuestPlanId(),
                revision.getFields().title(), importJson(importedSteps));
        var plan = findPlanByKey(owner, request.getGuestPlanId());
        if (created == 0) {
            return imported(plan, request, importedSteps);
        }
        for (long stepId : importedSteps) {
            addProgress(new GrowPlanProgressId(plan.getId(), stepId), revision.getId());
        }
        return new ImportResult(plan.getId());
    }

    @Transactional
    public PlanDetail complete(long owner, long planId, long stepId, boolean completed) {
        var plan = plans.findForUpdateByOwnerIdAndId(owner, planId).orElseThrow(GrowGuideService::planNotFound);
        var revision = revisions.findForReadById(plan.getRevision().getId()).orElseThrow();
        var guide = detail(requireAvailable(revision));
        validateSteps(guide.steps().stream().map(GuideStep::id).toList(), Set.of(stepId));
        var progressId = new GrowPlanProgressId(planId, stepId);
        if (completed) {
            if (!progress.existsById(progressId)) {
                addProgress(progressId, revision.getId());
            }
        } else {
            progress.deleteById(progressId);
        }
        return new PlanDetail(planId, plan.getName(), guide, progress.findCompletedStepIds(planId));
    }

    public Page<StaffGuideSummary> staffGuides(Pageable page) {
        return guides.findStaffGuides(page)
                .map(row -> new StaffGuideSummary(row.getId(), row.getSlug(), row.getTitle(),
                        row.getPublishedRevisionId(), row.getHasDraft()));
    }

    public StaffGuide staffGuide(long id) {
        return staffDetail(guides.findById(id).orElseThrow(GrowGuideService::guideNotFound));
    }

    public GuideDraft editRevision(long id, long revisionId) {
        var revision = revisions.findByGuideIdAndId(id, revisionId).orElseThrow(GrowGuideService::guideNotFound);
        var stepInputs = steps.findByRevisionIdOrderByPosition(revisionId).stream()
                .map(step -> new StepInput(step.getTitle(), step.getBody())).toList();
        return new GuideDraft(revision.getFields(), stepInputs);
    }

    @Transactional
    public StaffGuide createDraft(CreateGrowGuideRequest request) {
        var guide = new GrowGuide();
        guide.setSlug(request.getSlug());
        guide.setDraft(draftContent(request.getDraft()));
        try {
            guides.saveAndFlush(guide);
        } catch (DataIntegrityViolationException ex) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_SLUG_REUSED);
        }
        return staffDetail(guide);
    }

    @Transactional
    public StaffGuide saveDraft(long id, SaveGrowGuideDraftRequest request) {
        var guide = guideForUpdate(id);
        if (request.getDraftVersion() != null && guide.getDraftVersion() != request.getDraftVersion()) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_DRAFT_CHANGED);
        }
        guide.setDraft(draftContent(request));
        guide.setDraftVersion(guide.getDraftVersion() + 1);
        return staffDetail(guide);
    }

    @Transactional
    public StaffGuide publish(long id, long draftVersion) {
        var guide = guideForUpdate(id);
        var draft = guide.getDraft();
        if (draft == null) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_DRAFT_REQUIRED);
        }
        if (guide.getDraftVersion() != draftVersion) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_DRAFT_CHANGED);
        }

        var fields = draft.fields();
        var revision = new GrowGuideRevision();
        revision.setGuide(guide);
        revision.setVersion(revisions.latestVersion(id) + 1);
        revision.setFields(fields);
        revision.setSearchText(normalize(String.join(" ", fields.title(), guide.getSlug(),
                fields.summary(), String.join(" ", fields.aliases()))));
        revisions.save(revision);

        int position = 0;
        for (StepInput input : draft.steps()) {
            var step = new GrowGuideStep();
            step.setRevisionId(revision.getId());
            step.setPosition(++position);
            step.setTitle(input.title());
            step.setBody(input.body());
            steps.save(step);
        }
        guide.setPublishedRevisionId(revision.getId());
        guide.setDraft(null);
        return staffDetail(guide);
    }

    @Transactional
    public StaffGuide unpublish(long id) {
        var guide = guideForUpdate(id);
        guide.setPublishedRevisionId(null);
        return staffDetail(guide);
    }

    @Transactional
    public StaffGuide withdraw(long id, long revisionId) {
        var guide = guideForUpdate(id);
        var revision = revisions.findByGuideIdAndId(id, revisionId).orElseThrow(GrowGuideService::guideNotFound);
        if (revision.getWithdrawnAt() == null) {
            revision.setWithdrawnAt(Instant.now());
        }
        if (Long.valueOf(revisionId).equals(guide.getPublishedRevisionId())) {
            guide.setPublishedRevisionId(null);
        }
        return staffDetail(guide);
    }

    private GrowGuide guideForUpdate(long id) {
        return guides.findForUpdateById(id).orElseThrow(GrowGuideService::guideNotFound);
    }

    private GrowPlan findPlanByKey(long owner, UUID requestKey) {
        return plans.findByOwnerIdAndRequestKey(owner, requestKey).orElseThrow();
    }

    private PlanDetail saved(GrowPlan plan, SaveGrowPlanRequest request) {
        var revision = plan.getRevision();
        if (plan.getImportedSteps() != null || !revision.getGuide().getSlug().equals(request.getSlug())
                || revision.getVersion() != request.getVersion() || !plan.getName().equals(planName(request, revision))) {
            throw requestConflict();
        }
        return planDetail(plan);
    }

    private static String planName(SaveGrowPlanRequest request, GrowGuideRevision revision) {
        return request.getName() == null || request.getName().isBlank()
                ? revision.getFields().title() : request.getName().strip();
    }

    private static ImportResult imported(GrowPlan plan, ImportGrowPlanRequest request, List<Long> importedSteps) {
        var revision = plan.getRevision();
        if (!revision.getId().equals(request.getRevisionId()) || !revision.getGuide().getId().equals(request.getGuideId())
                || !importedSteps.equals(plan.getImportedSteps())) {
            throw requestConflict();
        }
        return new ImportResult(plan.getId());
    }

    private String importJson(List<Long> importedSteps) {
        try {
            return json.writeValueAsString(importedSteps);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize imported guide step IDs", ex);
        }
    }

    private void addProgress(GrowPlanProgressId id, long revisionId) {
        var item = new GrowPlanProgress();
        item.setId(id);
        item.setRevisionId(revisionId);
        progress.save(item);
    }

    private static GuideSummary summary(long guideId, String slug, GuideFields fields) {
        return new GuideSummary(guideId, slug, fields.title(), fields.language(), fields.kind(),
                fields.group(), fields.summary(), fields.setups());
    }

    private GuideDetail detail(GrowGuideRevision revision) {
        var guideSteps = steps.findByRevisionIdOrderByPosition(revision.getId()).stream()
                .map(step -> new GuideStep(step.getId(), step.getTitle(), step.getBody())).toList();
        var guide = revision.getGuide();
        var fields = revision.getFields();
        return new GuideDetail(summary(guide.getId(), guide.getSlug(), fields),
                revision.getId(), revision.getVersion(), fields, guideSteps);
    }

    private PlanDetail planDetail(GrowPlan plan) {
        return new PlanDetail(plan.getId(), plan.getName(), detail(requireAvailable(plan.getRevision())),
                progress.findCompletedStepIds(plan.getId()));
    }

    private static GrowGuideRevision requireAvailable(GrowGuideRevision revision) {
        if (revision.getWithdrawnAt() != null) {
            throw new ApplicationException(HttpStatus.GONE, ERROR_GROW_GUIDE_WITHDRAWN);
        }
        return revision;
    }

    private StaffGuide staffDetail(GrowGuide guide) {
        var history = revisions.findByGuideIdOrderByVersionDesc(guide.getId()).stream()
                .map(revision -> new StaffRevision(revision.getId(), revision.getVersion(),
                        revision.getFields().title(), revision.getWithdrawnAt() != null)).toList();
        var draft = guide.getDraft();
        var draftResponse = draft == null ? null : new GuideDraft(draft.fields(), draft.steps());
        return new StaffGuide(guide.getId(), guide.getSlug(), guide.getPublishedRevisionId(),
                guide.getDraftVersion(), draftResponse, history);
    }

    private static void validateSteps(List<Long> steps, Set<Long> selected) {
        if (!steps.containsAll(selected)) {
            throw new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_STEP_NOT_FOUND);
        }
    }

    private static GuideDraftContent draftContent(SaveGrowGuideDraftRequest request) {
        var fields = request.getFields();
        if (fields.group().getKind() != fields.kind()) {
            throw new ApplicationException(HttpStatus.BAD_REQUEST, ERROR_GROW_GUIDE_WRONG_GROUP);
        }
        return new GuideDraftContent(fields, request.getSteps());
    }

    private static String enumName(Enum<?> value) {
        return value == null ? "" : value.name();
    }

    private static String normalize(String query) {
        return query == null ? "" : Normalizer.normalize(query, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).strip().replaceAll("(?U)\\s+", " ");
    }

    private static ApplicationException guideNotFound() {
        return new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_GUIDE_NOT_FOUND);
    }

    private static ApplicationException planNotFound() {
        return new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_PLAN_NOT_FOUND);
    }

    private static ApplicationException requestConflict() {
        return new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_PLAN_REQUEST_REUSED);
    }
}
