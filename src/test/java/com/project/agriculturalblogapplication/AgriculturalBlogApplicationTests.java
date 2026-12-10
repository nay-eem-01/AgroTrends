package com.project.agriculturalblogapplication;

import com.project.agriculturalblogapplication.config.GrowGuideCatalogLoader;
import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideLanguage;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.request.CreateGrowGuideRequest;
import com.project.agriculturalblogapplication.model.request.CreateQuestionRequest;
import com.project.agriculturalblogapplication.model.request.ImportGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowGuideDraftRequest;
import com.project.agriculturalblogapplication.model.request.SaveGrowPlanRequest;
import com.project.agriculturalblogapplication.model.request.StepInput;
import com.project.agriculturalblogapplication.entities.Author;
import com.project.agriculturalblogapplication.entities.ExpertBadge;
import com.project.agriculturalblogapplication.entities.ReputationEvent;
import com.project.agriculturalblogapplication.entities.Blog;
import com.project.agriculturalblogapplication.entities.Category;
import com.project.agriculturalblogapplication.entities.Question;
import com.project.agriculturalblogapplication.entities.Tag;
import com.project.agriculturalblogapplication.entities.TagFollow;
import com.project.agriculturalblogapplication.entities.User;
import com.project.agriculturalblogapplication.enums.AscOrDescType;
import com.project.agriculturalblogapplication.enums.ReputationReason;
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import com.project.agriculturalblogapplication.model.AgriInfo;
import com.project.agriculturalblogapplication.model.response.ExpertSummaryResponse;
import com.project.agriculturalblogapplication.model.response.QuestionResponse;
import com.project.agriculturalblogapplication.payloads.PaginationArgs;
import com.project.agriculturalblogapplication.repositories.BlogRepositories;
import com.project.agriculturalblogapplication.repositories.ImageReferenceRepository;
import com.project.agriculturalblogapplication.security.service.CustomUserDetails;
import com.project.agriculturalblogapplication.service.AiService;
import com.project.agriculturalblogapplication.service.AuthorProfileService;
import com.project.agriculturalblogapplication.service.FollowService;
import com.project.agriculturalblogapplication.service.GrowGuideService;
import com.project.agriculturalblogapplication.service.LaunchMetricsService;
import com.project.agriculturalblogapplication.service.QuestionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AgriculturalBlogApplicationTests {

    @Autowired
    private EntityManager entities;

    @Autowired
    private FollowService follows;

    @Autowired
    private QuestionService questions;

    @Autowired
    private BlogRepositories blogs;

    @Autowired
    private AiService ai;

    @Autowired
    private AuthorProfileService profiles;

    @Autowired
    private GrowGuideService growGuides;

    @Test
    void loadsThePublishedCatalogOnce(@Autowired GrowGuideCatalogLoader loader) {
        var catalog = growGuides.guides(null, null, null, null, PageRequest.of(0, 20));
        assertTrue(catalog.getTotalElements() >= 8);
        var chilli = growGuides.guide("chilli");

        loader.load();

        assertEquals(catalog.getTotalElements(),
                growGuides.guides(null, null, null, null, PageRequest.of(0, 20)).getTotalElements());
        assertEquals(chilli, growGuides.guide("chilli"));
    }

    @Test
    @Transactional
    void categoryAndTagFollowsIncludeOnlyMatchingPublicContentAndReturnTheAuthorPhoto(
            @Autowired ImageReferenceRepository images, @Autowired LaunchMetricsService launchMetrics) {
        User reader = user("Test reader");
        User writer = user("Test writer");
        Author author = new Author();
        author.setUser(writer);
        author.setProfileImageUrl("https://images.example/writer.webp");
        entities.persist(author);
        Category rice = category("Test rice");
        Category soil = category("Test soil");
        Tag paddy = new Tag();
        paddy.setName("test paddy");
        entities.persist(paddy);
        TagFollow tagFollow = new TagFollow();
        tagFollow.setUser(reader);
        tagFollow.setTag(paddy);
        entities.persist(tagFollow);

        Question byCategory = question(writer, rice, false, Set.of());
        Question byTag = question(writer, soil, false, Set.of(paddy));
        Question byBoth = question(writer, rice, false, Set.of(paddy));
        question(writer, soil, false, Set.of());
        Question hidden = question(writer, rice, true, Set.of(paddy));
        Blog story = new Blog();
        story.setAuthor(author);
        story.setCategory(rice);
        story.setTitle("Test profile photo");
        story.setContent("<img src='https://images.example/story.webp'>");
        entities.persist(story);
        entities.flush();
        entities.clear();

        assertTrue(images.isReferenced("https://images.example/story.webp"));
        assertTrue(images.isReferenced("https://images.example/writer.webp"));
        assertFalse(images.isReferenced("https://images.example/unused.webp"));
        assertTrue(launchMetrics.weeks(1).getFirst().questions() >= 3);

        CustomUserDetails principal = CustomUserDetails.build(reader);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        try {
            follows.followCategory(rice.getId(), "en");
            follows.followCategory(rice.getId(), "en");
            assertEquals(1, follows.followedCategories("en").size());

            var page = followedQuestions();
            assertEquals(Set.of(byCategory.getId(), byTag.getId(), byBoth.getId()), page.map(QuestionResponse::getQuestionId).toSet());
            assertTrue(page.stream().allMatch(question -> author.getProfileImageUrl().equals(question.getAuthorPhotoUrl())));
            assertEquals(story.getId(), blogs.findFollowingFeed(reader.getId(), PageRequest.of(0, 10)).getContent().getFirst().getId());
            assertNull(ai.questionAnswer(byCategory.getId(), "en"));
            assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                    () -> ai.questionAnswer(hidden.getId(), "en")).getHttpStatus());

            follows.unfollowCategory(rice.getId(), "en");
            assertTrue(follows.followedCategories("en").isEmpty());
            assertEquals(Set.of(byTag.getId(), byBoth.getId()), followedQuestions().map(QuestionResponse::getQuestionId).toSet());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @Transactional
    void recommendsUnfollowedExpertsByReputationInFollowedCategoriesAndPublicTags() {
        User reader = user("Recommendation reader");
        User riceExpert = user("Rice expert");
        User soilExpert = user("Soil expert");
        User followedExpert = user("Already followed");
        User unrelatedExpert = user("Hidden topic expert");
        Category rice = category("Recommendation rice");
        Category soil = category("Recommendation soil");
        Category hidden = category("Recommendation hidden");
        Tag tag = new Tag();
        tag.setName("recommendation test");
        entities.persist(tag);
        TagFollow tagFollow = new TagFollow();
        tagFollow.setUser(reader);
        tagFollow.setTag(tag);
        entities.persist(tagFollow);
        question(reader, soil, false, Set.of(tag));
        question(reader, rice, false, Set.of(tag));
        question(reader, hidden, true, Set.of(tag));

        expert(riceExpert, rice, 12);
        expert(soilExpert, soil, 25);
        reputation(soilExpert, soil, -5);
        reputation(riceExpert, hidden, 100);
        expert(followedExpert, rice, 200);
        expert(reader, rice, 200);
        expert(unrelatedExpert, hidden, 200);

        CustomUserDetails principal = CustomUserDetails.build(reader);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        try {
            follows.followCategory(rice.getId(), "en");
            follows.followAuthor(followedExpert.getId(), "en");
            entities.flush();

            var recommendations = profiles.recommendedExperts("en");
            assertEquals(List.of(soilExpert.getId(), riceExpert.getId()),
                    recommendations.stream().map(ExpertSummaryResponse::userId).toList());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @Transactional
    void findsPublishedBanglaGuidesAndKeepsPersonalPlansOnTheirOriginalSteps() {
        String alias = UUID.randomUUID().toString();
        var draft = growGuides.createDraft(new CreateGrowGuideRequest("fixture-chilli",
                guideFixture("মরিচ", GuideKind.PLANT, GuideGroup.VEGETABLE, alias)));
        assertTrue(growGuides.guides(null, null, null, alias, PageRequest.of(0, 20)).isEmpty());
        assertTrue(growGuides.staffGuides(PageRequest.of(0, 1)).getTotalElements() > 1);
        assertEquals("মরিচ", growGuides.staffGuides(PageRequest.of(0, 1)).getContent().getFirst().title());
        var published = growGuides.publish(draft.id(), draft.draftVersion());
        var original = growGuides.guide(draft.slug());
        assertEquals("মরিচ", growGuides.guides(null, null, GuideSetup.BALCONY,
                alias.toUpperCase(Locale.ROOT), PageRequest.of(0, 20)).getContent().getFirst().title());
        assertTrue(growGuides.guides(null, null, GuideSetup.SMALL_PLOT,
                alias, PageRequest.of(0, 20)).isEmpty());
        assertEquals(GuideLanguage.BN, original.guide().language());
        assertEquals(1, growGuides.guides(GuideKind.PLANT, GuideGroup.VEGETABLE, GuideSetup.BALCONY,
                alias.toUpperCase(Locale.ROOT), PageRequest.of(0, 1)).getTotalElements());
        assertTrue(growGuides.groups().stream().anyMatch(group -> group.group() == GuideGroup.VEGETABLE));
        assertEquals(published.publishedRevisionId(), original.revisionId());

        long owner = user("Guide owner").getId();
        long other = user("Other guide reader").getId();
        entities.flush();

        long step = original.steps().getFirst().id();
        var request = new SaveGrowPlanRequest(draft.slug(), original.version(), UUID.randomUUID(), "My plant");
        var plan = growGuides.save(owner, request);
        assertEquals(plan.id(), growGuides.save(owner, request).id());
        assertEquals(List.of(step), growGuides.complete(owner, plan.id(), step, true).completedSteps());
        assertEquals(List.of(step), growGuides.complete(owner, plan.id(), step, true).completedSteps());
        assertEquals(List.of(), growGuides.complete(owner, plan.id(), step, false).completedSteps());
        growGuides.complete(owner, plan.id(), step, true);

        var local = new ImportGrowPlanRequest(UUID.randomUUID(), original.guide().id(), original.revisionId(), Set.of(step));
        var imported = growGuides.importPlan(owner, local);
        assertEquals(List.of(step), growGuides.plan(owner, imported.planId()).completedSteps());
        growGuides.complete(owner, imported.planId(), step, false);
        assertEquals(imported.planId(), growGuides.importPlan(owner, local).planId());
        assertEquals(List.of(), growGuides.plan(owner, imported.planId()).completedSteps());
        var importedByOther = growGuides.importPlan(other, local);
        assertTrue(importedByOther.planId() != imported.planId());
        assertEquals(List.of(step), growGuides.plan(other, importedByOther.planId()).completedSteps());

        var nextDraft = growGuides.saveDraft(draft.id(),
                guideFixture("টবে মরিচ", GuideKind.PLANT, GuideGroup.VEGETABLE, "chilli"));
        growGuides.publish(draft.id(), nextDraft.draftVersion());
        var versionTwo = growGuides.guide(draft.slug());
        assertEquals(2, versionTwo.version());
        assertTrue(growGuides.available(draft.slug(), original.revisionId()));
        assertEquals(original.revisionId(), growGuides.plan(owner, plan.id()).guide().revisionId());
        assertEquals(List.of(step), growGuides.plan(owner, plan.id()).completedSteps());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                () -> growGuides.complete(owner, plan.id(), versionTwo.steps().getFirst().id(), true)).getHttpStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                () -> growGuides.plan(other, plan.id())).getHttpStatus());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApplicationException.class, () -> growGuides.importPlan(owner,
                new ImportGrowPlanRequest(local.getGuestPlanId(), local.getGuideId(), local.getRevisionId(), Set.of()))).getHttpStatus());

        var plans = growGuides.plans(owner, PageRequest.of(0, 1));
        assertEquals(2, plans.getTotalElements());
        assertEquals("মরিচ", plans.getContent().getFirst().guideTitle());

        growGuides.unpublish(draft.id());
        assertFalse(growGuides.available(draft.slug(), original.revisionId()));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                () -> growGuides.guide(draft.slug())).getHttpStatus());
        assertEquals(List.of(step), growGuides.plan(owner, plan.id()).completedSteps());
        assertEquals(plan.id(), growGuides.save(owner, request).id());
        growGuides.withdraw(draft.id(), original.revisionId());
        assertEquals(HttpStatus.GONE, assertThrows(ApplicationException.class,
                () -> growGuides.plan(owner, plan.id())).getHttpStatus());
        assertTrue(growGuides.plans(owner, PageRequest.of(0, 5)).stream()
                .allMatch(summary -> !summary.available() && summary.stepCount() == 0 && summary.completedCount() == 0));
    }

    @Test
    @Transactional
    void publishesEditsToNewReadersAndKeepsSavedPlansAfterDashboardDeletion() {
        var draft = growGuides.createDraft(new CreateGrowGuideRequest("dashboard-guide",
                guideFixture("Original checklist", GuideKind.PLANT, GuideGroup.HERB, "mint")));
        growGuides.publish(draft.id(), draft.draftVersion());
        var original = growGuides.guide(draft.slug());
        long owner = user("Guide follower").getId();
        long reader = user("New guide reader").getId();
        var saved = growGuides.save(owner, new SaveGrowPlanRequest(draft.slug(), 1, UUID.randomUUID(), null));
        long completed = original.steps().getFirst().id();
        growGuides.complete(owner, saved.id(), completed, true);

        var edit = growGuides.saveDraft(draft.id(), guideFixture("Updated checklist", GuideKind.PLANT, GuideGroup.HERB, "mint"));
        growGuides.publish(draft.id(), edit.draftVersion());
        assertEquals("Updated checklist", growGuides.guide(draft.slug()).content().title());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApplicationException.class,
                () -> growGuides.save(reader, new SaveGrowPlanRequest(draft.slug(), 1, UUID.randomUUID(), null))).getHttpStatus());
        var current = growGuides.save(reader, new SaveGrowPlanRequest(draft.slug(), 2, UUID.randomUUID(), null));
        assertEquals("Updated checklist", current.guide().content().title());

        growGuides.delete(draft.id());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                () -> growGuides.guide(draft.slug())).getHttpStatus());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApplicationException.class,
                () -> growGuides.staffGuide(draft.id())).getHttpStatus());
        var existing = growGuides.plan(owner, saved.id());
        assertEquals(original.revisionId(), existing.guide().revisionId());
        assertEquals(List.of(completed), existing.completedSteps());
    }

    @Test
    @Transactional
    void communityQuestionsKeepTheOriginalPublicStepAndFallBackWhenItIsWithdrawn() {
        var guide = growGuides.createDraft(new CreateGrowGuideRequest("guide-source-test",
                guideFixture("Old guide title", GuideKind.PLANT, GuideGroup.HERB, "mint")));
        growGuides.publish(guide.id(), guide.draftVersion());
        var original = growGuides.guide(guide.slug());
        var step = original.steps().getFirst();

        var draft = guideFixture("New guide title", GuideKind.PLANT, GuideGroup.HERB, "mint");
        draft.setSteps(List.of(new StepInput("New step", "New instructions", null)));
        var saved = growGuides.saveDraft(guide.id(), draft);
        growGuides.publish(guide.id(), saved.draftVersion());

        var author = user("Guide question author");
        var principal = CustomUserDetails.build(author);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        try {
            var request = new CreateQuestionRequest();
            request.setTitle("My tomato seedling droops");
            request.setContent("<p>I moved it yesterday.</p>");
            request.setCategoryId(category("Grow Guide questions").getId());
            request.setGuideStepId(step.id());
            var created = questions.create(request, "en");
            assertEquals("Old guide title", created.getGuideSource().guideTitle());
            assertEquals(step.title(), created.getGuideSource().stepTitle());
            assertEquals(step.id(), created.getGuideSource().stepId());
            assertEquals(guide.slug(), created.getGuideSource().guideSlug());
            assertEquals(original, growGuides.guide(guide.slug(), step.id()));

            entities.flush();
            entities.clear();
            assertEquals(created.getGuideSource(), questions.findById(created.getQuestionId(), "127.0.0.1").getGuideSource());
            growGuides.withdraw(guide.id(), original.revisionId());
            var fallback = questions.findById(created.getQuestionId(), "127.0.0.1").getGuideSource();
            assertEquals(step.title(), fallback.stepTitle());
            assertEquals(guide.slug(), fallback.guideSlug());
            assertNull(fallback.stepId());
            assertEquals("New guide title", growGuides.guide(guide.slug(), step.id()).content().title());

            request.setGuideStepId(null);
            assertNull(questions.create(request, "en").getGuideSource());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @Transactional
    void rejectsDraftSaveFromAnOlderEditorVersion() {
        var request = guideFixture("Original", GuideKind.PLANT, GuideGroup.HERB, "mint");
        var draft = growGuides.createDraft(new CreateGrowGuideRequest("stale-editor", request));
        var newer = guideFixture("Newer edit", GuideKind.PLANT, GuideGroup.HERB, "mint");
        newer.setDraftVersion(draft.draftVersion());
        growGuides.saveDraft(draft.id(), newer);

        request.setDraftVersion(draft.draftVersion());
        var error = assertThrows(ApplicationException.class, () -> growGuides.saveDraft(draft.id(), request));
        assertEquals(HttpStatus.CONFLICT, error.getHttpStatus());
        assertEquals("Newer edit", growGuides.staffGuide(draft.id()).draft().fields().title());
    }

    @Test
    void concurrentGuestImportsSaveOnePlanAndOneProgressRow(@Autowired TransactionTemplate transactions,
                                                            @Autowired JdbcTemplate jdbc) throws Exception {
        long owner = transactions.execute(status -> user("Concurrent plan owner").getId());
        var draft = growGuides.createDraft(new CreateGrowGuideRequest("test-" + UUID.randomUUID(),
                guideFixture("Mint", GuideKind.PLANT, GuideGroup.HERB, "mint")));
        try {
            growGuides.publish(draft.id(), draft.draftVersion());
            var guide = growGuides.guide(draft.slug());
            long step = guide.steps().getFirst().id();
            var request = new ImportGrowPlanRequest(UUID.randomUUID(), draft.id(), guide.revisionId(), Set.of(step));

            var start = new CountDownLatch(1);
            try (var executor = Executors.newFixedThreadPool(2)) {
                var first = executor.submit(() -> {
                    start.await();
                    return growGuides.importPlan(owner, request).planId();
                });
                var second = executor.submit(() -> {
                    start.await();
                    return growGuides.importPlan(owner, request).planId();
                });
                start.countDown();
                long planId = first.get(10, TimeUnit.SECONDS);
                assertEquals(planId, second.get(10, TimeUnit.SECONDS));
                assertEquals(List.of(step), growGuides.plan(owner, planId).completedSteps());
                assertEquals(1, growGuides.plans(owner, PageRequest.of(0, 10)).getTotalElements());
            }
        } finally {
            transactions.executeWithoutResult(status -> {
                jdbc.update("DELETE FROM public.users WHERE id = ?", owner);
                jdbc.update("UPDATE grow_guide SET published_revision_id = NULL WHERE id = ?", draft.id());
                jdbc.update("""
                        DELETE FROM grow_guide_step WHERE revision_id IN
                        (SELECT id FROM grow_guide_revision WHERE guide_id = ?)
                        """, draft.id());
                jdbc.update("DELETE FROM grow_guide_revision WHERE guide_id = ?", draft.id());
                jdbc.update("DELETE FROM grow_guide WHERE id = ?", draft.id());
            });
        }
    }

    private static SaveGrowGuideDraftRequest guideFixture(String title, GuideKind kind,
                                                          GuideGroup group, String alias) {
        var request = new SaveGrowGuideDraftRequest();
        request.setFields(new GuideFields(
                GuideLanguage.BN, kind, group, title, "পরীক্ষার নির্দেশিকা", null, List.of(alias),
                Set.of(GuideSetup.BALCONY), null, null, null, List.of(), List.of(), null, null,
                List.of(), List.of(), null));
        request.setSteps(List.of(new StepInput("টব দেখুন", "পরীক্ষার ধাপ।", null)));
        return request;
    }

    private void expert(User user, Category category, int points) {
        Author author = new Author();
        author.setUser(user);
        entities.persist(author);
        ExpertBadge badge = new ExpertBadge();
        badge.setUser(user);
        badge.setTopic(category);
        badge.setFieldTitle("Agronomy");
        entities.persist(badge);
        reputation(user, category, points);
    }

    private void reputation(User user, Category category, int points) {
        ReputationEvent event = new ReputationEvent();
        event.setUser(user);
        event.setTopic(category);
        event.setReason(ReputationReason.ANSWER_ACCEPTED);
        event.setPoints(points);
        entities.persist(event);
    }

    private Page<QuestionResponse> followedQuestions() {
        return questions.getAll(new PaginationArgs(0, 10, "creationDate", AscOrDescType.desc),
                null, null, false, true, new AgriInfo(null, null, null, null), "en");
    }

    private User user(String name) {
        User user = new User();
        user.setName(name);
        user.setRoles(Set.of());
        entities.persist(user);
        return user;
    }

    private Category category(String name) {
        Category category = new Category();
        category.setCategoryName(name);
        entities.persist(category);
        return category;
    }

    private Question question(User writer, Category category, boolean hidden, Set<Tag> tags) {
        Question question = new Question();
        question.setUser(writer);
        question.setCategory(category);
        question.setTitle("Test question");
        question.setContent("Test text");
        question.setHidden(hidden);
        question.setTags(tags);
        entities.persist(question);
        return question;
    }
}
