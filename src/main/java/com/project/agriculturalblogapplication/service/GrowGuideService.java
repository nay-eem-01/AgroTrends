package com.project.agriculturalblogapplication.service;

import com.project.agriculturalblogapplication.entities.GrowGuide;
import com.project.agriculturalblogapplication.entities.GrowGuideRevision;
import com.project.agriculturalblogapplication.entities.GrowGuideStep;
import com.project.agriculturalblogapplication.entities.GrowPlan;
import com.project.agriculturalblogapplication.entities.GrowPlanProgress;
import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import com.project.agriculturalblogapplication.model.GuideDraftContent;
import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.request.CreateGrowGuideRequest;
import com.project.agriculturalblogapplication.model.request.ImportGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowGuideDraftRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowPlanRequest;
import com.project.agriculturalblogapplication.model.response.GroupSummary;
import com.project.agriculturalblogapplication.model.response.GuideDetail;
import com.project.agriculturalblogapplication.model.response.GuideDraft;
import com.project.agriculturalblogapplication.model.response.GuideDraftStep;
import com.project.agriculturalblogapplication.model.response.GuideStep;
import com.project.agriculturalblogapplication.model.response.GuideSummary;
import com.project.agriculturalblogapplication.model.response.ImportResult;
import com.project.agriculturalblogapplication.model.response.PlanDetail;
import com.project.agriculturalblogapplication.model.response.PlanSummary;
import com.project.agriculturalblogapplication.model.response.QuestionGuideSource;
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
import java.util.function.Supplier;

import static com.project.agriculturalblogapplication.constatnt.AppConstants.DEFAULT_LANGUAGE_CODE;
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
    private final UserService users;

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
        return guide(slug, null);
    }

    public GuideDetail guide(String slug, Long stepId) {
        var guide = guides.findBySlugAndPublishedRevisionIsNotNull(slug)
                .orElseThrow(GrowGuideService::guideNotFound);
        var revision = stepId == null ? guide.getPublishedRevision()
                : steps.findByIdAndRevisionGuideIdAndRevisionWithdrawnAtIsNull(stepId, guide.getId())
                        .map(GrowGuideStep::getRevision).orElseGet(guide::getPublishedRevision);
        return detail(revision);
    }

    public GrowGuideStep questionStep(long stepId, String lang) {
        return steps.findById(stepId)
                .filter(step -> step.getRevision().getWithdrawnAt() == null
                        && step.getRevision().getGuide().getPublishedRevision() != null)
                .orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_GUIDE_STEP_UNAVAILABLE, lang));
    }

    public QuestionGuideSource questionSource(GrowGuideStep step) {
        var revision = step.getRevision();
        var guide = revision.getGuide();
        var fields = revision.getFields();
        boolean publicGuide = guide.getPublishedRevision() != null;
        return new QuestionGuideSource(fields.title(), step.getTitle(), fields.language(),
                publicGuide ? guide.getSlug() : null,
                publicGuide && revision.getWithdrawnAt() == null ? step.getId() : null);
    }

    public boolean available(String slug, long revisionId) {
        return revisions.existsByGuideSlugAndIdAndGuidePublishedRevisionIsNotNullAndWithdrawnAtIsNull(slug, revisionId);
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
        var guide = guides.findForUpdateBySlug(request.getSlug()).orElseThrow(GrowGuideService::guideNotFound);
        existing = plans.findByOwnerIdAndRequestKey(owner, request.getRequestKey());
        if (existing.isPresent()) {
            return saved(existing.get(), request);
        }
        var revision = publishedRevision(guide);
        if (revision.getVersion() != request.getVersion()) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_UPDATED);
        }
        return planDetail(createPlan(owner, revision, request.getRequestKey(), planName(request, revision), null));
    }

    @Transactional
    public ImportResult importPlan(long owner, ImportGrowPlanRequest request) {
        var existing = plans.findByOwnerIdAndRequestKey(owner, request.getGuestPlanId());
        List<Long> importedSteps = request.getCompletedStepIds().stream().sorted().toList();
        if (existing.isPresent()) {
            return imported(existing.get(), request, importedSteps);
        }

        var guide = guideForUpdate(request.getGuideId());
        existing = plans.findByOwnerIdAndRequestKey(owner, request.getGuestPlanId());
        if (existing.isPresent()) {
            return imported(existing.get(), request, importedSteps);
        }
        publishedRevision(guide);
        var revision = revisions.findByGuideIdAndIdAndWithdrawnAtIsNull(guide.getId(), request.getRevisionId())
                .orElseThrow(GrowGuideService::guideNotFound);
        var revisionSteps = steps.findByRevisionIdOrderByPosition(revision.getId());
        validateSteps(revisionSteps.stream().map(GrowGuideStep::getId).toList(), request.getCompletedStepIds());
        var plan = createPlan(owner, revision, request.getGuestPlanId(), revision.getFields().title(), importedSteps);
        for (var step : revisionSteps) {
            if (request.getCompletedStepIds().contains(step.getId())) {
                addProgress(plan, step);
            }
        }
        return new ImportResult(plan.getId());
    }

    @Transactional
    public PlanDetail complete(long owner, long planId, long stepId, boolean completed) {
        var plan = plans.findForUpdateByOwnerIdAndId(owner, planId).orElseThrow(GrowGuideService::planNotFound);
        var revision = revisions.findForReadById(plan.getRevision().getId()).orElseThrow();
        requireAvailable(revision);
        var step = steps.findByIdAndRevisionId(stepId, revision.getId())
                .orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_STEP_NOT_FOUND));
        if (completed) {
            if (!progress.existsByPlanIdAndStepId(planId, stepId)) {
                addProgress(plan, step);
            }
        } else {
            progress.deleteByPlanIdAndStepId(planId, stepId);
        }
        return planDetail(plan);
    }

    public Page<StaffGuideSummary> staffGuides(Pageable page) {
        return guides.findByDeletedAtIsNullOrderByIdDesc(page)
                .map(guide -> new StaffGuideSummary(guide.getId(), guide.getSlug(), guide.getTitle(),
                        publishedRevisionId(guide), guide.getDraft() != null));
    }

    public StaffGuide staffGuide(long id) {
        return staffDetail(guides.findByIdAndDeletedAtIsNull(id).orElseThrow(GrowGuideService::guideNotFound));
    }

    public GuideDraft editRevision(long id, long revisionId) {
        var revision = revisions.findByGuideIdAndIdAndGuideDeletedAtIsNull(id, revisionId)
                .orElseThrow(GrowGuideService::guideNotFound);
        var stepInputs = steps.findByRevisionIdOrderByPosition(revisionId).stream()
                .map(step -> new GuideDraftStep(step.getTitle(), step.getBody(), step.getDetails())).toList();
        return new GuideDraft(revision.getFields(), stepInputs);
    }

    @Transactional
    public StaffGuide createDraft(CreateGrowGuideRequest request) {
        var guide = new GrowGuide();
        guide.setSlug(request.getSlug());
        var draft = draftContent(request.getDraft());
        guide.setDraft(draft);
        guide.setTitle(draft.fields().title());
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
        var draft = draftContent(request);
        guide.setDraft(draft);
        guide.setTitle(draft.fields().title());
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

        int nextVersion = revisions.findFirstByGuideIdOrderByVersionDesc(guide.getId())
                .map(GrowGuideRevision::getVersion).orElse(0) + 1;
        publishRevision(guide, draft, nextVersion);
        return staffDetail(guide);
    }

    @Transactional
    public void seedCatalog(Supplier<List<CreateGrowGuideRequest>> catalog) {
        if (guides.existsBy()) {
            return;
        }
        guides.lockCatalogSeed();
        if (guides.existsBy()) {
            return;
        }
        for (var entry : catalog.get()) {
            var draft = draftContent(entry.getDraft());
            var guide = new GrowGuide();
            guide.setSlug(entry.getSlug());
            guide.setTitle(draft.fields().title());
            guides.save(guide);
            publishRevision(guide, draft, 1);
        }
    }

    private void publishRevision(GrowGuide guide, GuideDraftContent draft, int version) {
        var fields = draft.fields();
        var revision = new GrowGuideRevision();
        revision.setGuide(guide);
        revision.setVersion(version);
        revision.setFields(fields);
        revision.setSearchText(normalize(String.join(" ", fields.title(), guide.getSlug(),
                fields.summary(), String.join(" ", fields.aliases()))));
        revisions.save(revision);

        int position = 0;
        for (var input : draft.steps()) {
            var step = new GrowGuideStep();
            step.setRevision(revision);
            step.setPosition(++position);
            step.setTitle(input.title());
            step.setBody(input.body());
            step.setDetails(input.details());
            steps.save(step);
        }
        guide.setPublishedRevision(revision);
        guide.setDraft(null);
    }

    @Transactional
    public void delete(long id) {
        var guide = guideForUpdate(id);
        guide.setPublishedRevision(null);
        guide.setDraft(null);
        guide.setDeletedAt(Instant.now());
    }

    @Transactional
    public StaffGuide unpublish(long id) {
        var guide = guideForUpdate(id);
        guide.setPublishedRevision(null);
        return staffDetail(guide);
    }

    @Transactional
    public StaffGuide withdraw(long id, long revisionId) {
        var guide = guideForUpdate(id);
        var revision = revisions.findByGuideIdAndId(id, revisionId).orElseThrow(GrowGuideService::guideNotFound);
        if (revision.getWithdrawnAt() == null) {
            revision.setWithdrawnAt(Instant.now());
        }
        if (Long.valueOf(revisionId).equals(publishedRevisionId(guide))) {
            guide.setPublishedRevision(null);
        }
        return staffDetail(guide);
    }

    private GrowGuide guideForUpdate(long id) {
        return guides.findForUpdateByIdAndDeletedAtIsNull(id).orElseThrow(GrowGuideService::guideNotFound);
    }

    private GrowPlan createPlan(long owner, GrowGuideRevision revision, UUID requestKey, String name,
                                List<Long> importedSteps) {
        var plan = new GrowPlan();
        plan.setOwner(users.findByIdWithException(owner, DEFAULT_LANGUAGE_CODE));
        plan.setRevision(revision);
        plan.setRequestKey(requestKey);
        plan.setName(name);
        plan.setImportedSteps(importedSteps);
        try {
            return plans.saveAndFlush(plan);
        } catch (DataIntegrityViolationException ex) {
            throw requestConflict();
        }
    }

    private static Long publishedRevisionId(GrowGuide guide) {
        return guide.getPublishedRevision() == null ? null : guide.getPublishedRevision().getId();
    }

    private static GrowGuideRevision publishedRevision(GrowGuide guide) {
        var revision = guide.getPublishedRevision();
        if (revision == null) {
            throw guideNotFound();
        }
        return revision;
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

    private void addProgress(GrowPlan plan, GrowGuideStep step) {
        var item = new GrowPlanProgress();
        item.setPlan(plan);
        item.setStep(step);
        progress.save(item);
    }

    private static GuideSummary summary(long guideId, String slug, GuideFields fields) {
        return new GuideSummary(guideId, slug, fields.title(), fields.language(), fields.kind(),
                fields.group(), fields.summary(), fields.setups());
    }

    private GuideDetail detail(GrowGuideRevision revision) {
        var guideSteps = steps.findByRevisionIdOrderByPosition(revision.getId()).stream()
                .map(step -> new GuideStep(step.getId(), step.getTitle(), step.getBody(), step.getDetails())).toList();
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
        var draftResponse = draft == null ? null : new GuideDraft(draft.fields(), draft.steps().stream()
                .map(step -> new GuideDraftStep(step.title(), step.body(), step.details())).toList());
        return new StaffGuide(guide.getId(), guide.getSlug(), publishedRevisionId(guide),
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
        var checklist = request.getSteps().stream()
                .map(step -> new GuideDraftContent.Step(step.title(), step.body(), step.details())).toList();
        return new GuideDraftContent(fields, checklist);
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
