package com.project.agriculturalblogapplication.service;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideSetup;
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
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import com.project.agriculturalblogapplication.repositories.GrowGuideRepository;
import com.project.agriculturalblogapplication.repositories.GrowGuideRepository.EditorialGuide;
import com.project.agriculturalblogapplication.repositories.GrowGuideRepository.Revision;
import com.project.agriculturalblogapplication.repositories.GrowGuideRepository.SavedPlan;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.project.agriculturalblogapplication.constatnt.ErrorCode.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrowGuideService {

    private final GrowGuideRepository repository;

    public Page<GuideSummary> guides(GuideKind kind, GuideGroup group, GuideSetup setup, String query, Pageable page) {
        return repository.publicGuides(kind, group, setup, normalize(query), page);
    }

    public List<GroupSummary> groups() {
        return repository.publicGroups();
    }

    public GuideDetail guide(String slug) {
        return detail(repository.publicRevision(slug).orElseThrow(GrowGuideService::guideNotFound));
    }

    public boolean available(String slug, long revisionId) {
        return repository.available(slug, revisionId);
    }

    public Page<PlanSummary> plans(long owner, Pageable page) {
        return repository.plans(owner, page);
    }

    public PlanDetail plan(long owner, long planId) {
        return planDetail(ownedPlan(owner, planId, false));
    }

    @Transactional
    public PlanDetail save(long owner, SaveGrowPlanRequest request) {
        var revision = repository.lockAvailableRevision(request.getSlug(), request.getVersion())
                .orElseThrow(GrowGuideService::guideNotFound);
        String name = request.getName() == null || request.getName().isBlank() ? revision.fields().title() : request.getName().strip();
        var inserted = repository.insertPlan(owner, revision.id(), request.getRequestKey(), name, null);
        if (inserted.isPresent()) {
            return new PlanDetail(inserted.get(), name, detail(revision), List.of());
        }
        var existing = repository.plan(owner, request.getRequestKey()).orElseThrow();
        if (existing.importedSteps() != null || existing.revisionId() != revision.id() || !existing.name().equals(name)) {
            throw requestConflict();
        }
        return planDetail(existing);
    }

    @Transactional
    public ImportResult importPlan(long owner, ImportGrowPlanRequest request) {
        var existing = repository.plan(owner, request.getGuestPlanId());
        if (existing.isPresent()) {
            return imported(existing.get(), request);
        }
        var revision = repository.lockAvailableRevision(request.getGuideId(), request.getRevisionId())
                .orElseThrow(GrowGuideService::guideNotFound);
        validateSteps(repository.steps(revision.id()), request.getCompletedStepIds());
        var inserted = repository.insertPlan(owner, revision.id(), request.getGuestPlanId(), revision.fields().title(),
                request.getCompletedStepIds().stream().sorted().toList());
        if (inserted.isEmpty()) {
            return imported(repository.plan(owner, request.getGuestPlanId()).orElseThrow(), request);
        }
        for (long step : request.getCompletedStepIds()) {
            repository.setComplete(inserted.get(), revision.id(), step, true);
        }
        return new ImportResult(inserted.get());
    }

    @Transactional
    public PlanDetail complete(long owner, long planId, long step, boolean completed) {
        SavedPlan plan = ownedPlan(owner, planId, true);
        GuideDetail guide = detail(planRevision(plan, true));
        validateSteps(guide.steps(), Set.of(step));
        repository.setComplete(planId, guide.revisionId(), step, completed);
        return new PlanDetail(plan.id(), plan.name(), guide, repository.completed(planId));
    }

    public Page<StaffGuideSummary> staffGuides(Pageable page) {
        return repository.staffGuides(page);
    }

    public StaffGuide staffGuide(long id) {
        return staffDetail(editorialGuide(id, false));
    }

    public GuideDraft editRevision(long id, long revisionId) {
        var revision = repository.revision(revisionId).filter(item -> item.guideId() == id)
                .orElseThrow(GrowGuideService::guideNotFound);
        var steps = repository.steps(revisionId).stream().map(step -> new StepInput(step.title(), step.body())).toList();
        return new GuideDraft(revision.fields(), steps);
    }

    @Transactional
    public StaffGuide createDraft(CreateGrowGuideRequest request) {
        var draft = draftContent(request.getDraft());
        validateDraft(draft);
        long id = repository.createDraft(request.getSlug(), draft).orElseThrow(() ->
                new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_SLUG_REUSED));
        return staffGuide(id);
    }

    @Transactional
    public StaffGuide saveDraft(long id, SaveGrowGuideDraftRequest request) {
        editorialGuide(id, true);
        var draft = draftContent(request);
        validateDraft(draft);
        repository.saveDraft(id, draft);
        return staffGuide(id);
    }

    @Transactional
    public StaffGuide publish(long id, long draftVersion) {
        var guide = editorialGuide(id, true);
        if (guide.draft() == null) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_DRAFT_REQUIRED);
        }
        if (guide.draftVersion() != draftVersion) {
            throw new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_GUIDE_DRAFT_CHANGED);
        }
        var fields = guide.draft().fields();
        repository.publish(id, guide.draft(), normalize(String.join(" ", fields.title(), guide.slug(),
                fields.summary(), String.join(" ", fields.aliases()))));
        return staffGuide(id);
    }

    @Transactional
    public StaffGuide unpublish(long id) {
        editorialGuide(id, true);
        repository.unpublish(id);
        return staffGuide(id);
    }

    @Transactional
    public StaffGuide withdraw(long id, long revisionId) {
        editorialGuide(id, true);
        if (!repository.withdraw(id, revisionId)) throw guideNotFound();
        return staffGuide(id);
    }

    private GuideDetail detail(Revision revision) {
        return new GuideDetail(GrowGuideRepository.summary(revision.guideId(), revision.slug(), revision.fields()),
                revision.id(), revision.version(), revision.fields(), repository.steps(revision.id()));
    }

    private PlanDetail planDetail(SavedPlan plan) {
        return new PlanDetail(plan.id(), plan.name(), detail(planRevision(plan, false)), repository.completed(plan.id()));
    }

    private Revision planRevision(SavedPlan plan, boolean lock) {
        return repository.revision(plan.revisionId(), lock).filter(revision -> !revision.withdrawn())
                .orElseThrow(() -> new ApplicationException(HttpStatus.GONE, ERROR_GROW_GUIDE_WITHDRAWN));
    }

    private SavedPlan ownedPlan(long owner, long id, boolean lock) {
        return repository.plan(owner, id, lock)
                .orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_PLAN_NOT_FOUND));
    }

    private ImportResult imported(SavedPlan existing, ImportGrowPlanRequest request) {
        if (existing.importedSteps() == null || existing.revisionId() != request.getRevisionId()
                || !existing.importedSteps().equals(request.getCompletedStepIds().stream().sorted().toList())
                || repository.revision(existing.revisionId()).orElseThrow().guideId() != request.getGuideId()) {
            throw requestConflict();
        }
        return new ImportResult(existing.id());
    }

    private EditorialGuide editorialGuide(long id, boolean lock) {
        return repository.staffGuide(id, lock).orElseThrow(GrowGuideService::guideNotFound);
    }

    private StaffGuide staffDetail(EditorialGuide guide) {
        return new StaffGuide(guide.id(), guide.slug(), guide.publishedRevisionId(), guide.draftVersion(), guide.draft(),
                repository.staffRevisions(guide.id()));
    }

    private static void validateSteps(List<GuideStep> steps, Set<Long> selected) {
        if (!steps.stream().map(GuideStep::id).toList().containsAll(selected)) {
            throw new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_STEP_NOT_FOUND);
        }
    }

    private static GuideDraft draftContent(SaveGrowGuideDraftRequest request) {
        return new GuideDraft(request.getFields(), request.getSteps());
    }

    private static void validateDraft(GuideDraft draft) {
        if (draft.fields().group().getKind() != draft.fields().kind()) {
            throw new ApplicationException(HttpStatus.BAD_REQUEST, ERROR_GROW_GUIDE_WRONG_GROUP);
        }
    }

    private static String normalize(String query) {
        return query == null ? "" : Normalizer.normalize(query, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).strip().replaceAll("(?U)\\s+", " ");
    }

    private static ApplicationException guideNotFound() {
        return new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_GUIDE_NOT_FOUND);
    }

    private static ApplicationException requestConflict() {
        return new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_PLAN_REQUEST_REUSED);
    }
}
