package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.enums.GuideGroup;
import com.project.agriculturalblogapplication.enums.GuideKind;
import com.project.agriculturalblogapplication.enums.GuideSetup;
import com.project.agriculturalblogapplication.model.GuideFields;
import com.project.agriculturalblogapplication.model.StepInput;
import com.project.agriculturalblogapplication.model.response.GroupSummary;
import com.project.agriculturalblogapplication.model.response.GuideDraft;
import com.project.agriculturalblogapplication.model.response.GuideStep;
import com.project.agriculturalblogapplication.model.response.GuideSummary;
import com.project.agriculturalblogapplication.model.response.PlanSummary;
import com.project.agriculturalblogapplication.model.response.StaffGuideSummary;
import com.project.agriculturalblogapplication.model.response.StaffRevision;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;


@Repository
@RequiredArgsConstructor
public class GrowGuideRepository {

    private static final String PUBLISHED = """
            FROM grow_guides.guide g JOIN grow_guides.revision r ON r.id = g.published_revision_id
            WHERE r.withdrawn_at IS NULL
            """;
    private static final String FILTERS = """
            AND (:kind = '' OR r.fields->>'kind' = :kind)
            AND (:group = '' OR r.fields->>'group' = :group)
            AND (:setup = '' OR jsonb_exists(r.fields->'setups', :setup))
            AND (:q = '' OR strpos(r.search_text, :q) > 0)
            """;
    private static final String REVISION = """
            SELECT g.id AS guide_id, g.slug, r.id AS revision_id, r.version, r.fields,
                   r.withdrawn_at IS NOT NULL AS withdrawn
            FROM grow_guides.guide g JOIN grow_guides.revision r ON r.guide_id = g.id
            """;
    private static final String PLAN = """
            SELECT p.id, p.name, p.revision_id, p.imported_steps
            FROM grow_guides.plan p
            WHERE p.owner_id = :owner AND
            """;

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public record Revision(long guideId, String slug, long id, int version, GuideFields fields, boolean withdrawn) {}
    public record SavedPlan(long id, String name, long revisionId, List<Long> importedSteps) {}
    public record EditorialGuide(long id, String slug, Long publishedRevisionId, long draftVersion, GuideDraft draft) {}

    public Page<GuideSummary> publicGuides(GuideKind kind, GuideGroup group, GuideSetup setup, String query, Pageable page) {
        var filters = Map.of("kind", enumName(kind), "group", enumName(group), "setup", enumName(setup), "q", query);
        var rows = jdbc.sql("""
                SELECT g.id AS guide_id, g.slug, r.fields
                """ + PUBLISHED + FILTERS + """
                ORDER BY lower(r.fields->>'title'), g.slug
                LIMIT :size OFFSET :offset
                """).params(filters).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query((rs, index) -> summary(rs.getLong("guide_id"), rs.getString("slug"), fields(rs))).list();
        return PageableExecutionUtils.getPage(rows, page, () -> jdbc.sql("SELECT count(*) " + PUBLISHED + FILTERS)
                .params(filters).query(Long.class).single());
    }

    public List<GroupSummary> publicGroups() {
        return jdbc.sql("SELECT DISTINCT r.fields->>'kind' AS kind, r.fields->>'group' AS guide_group " + PUBLISHED)
                .query((rs, index) -> new GroupSummary(GuideKind.valueOf(rs.getString("kind")),
                        GuideGroup.valueOf(rs.getString("guide_group")))).list();
    }

    public Optional<Revision> publicRevision(String slug) {
        return jdbc.sql(REVISION + "WHERE g.slug = :slug AND g.published_revision_id = r.id AND r.withdrawn_at IS NULL")
                .param("slug", slug).query((rs, index) -> revision(rs)).optional();
    }

    public boolean available(String slug, long revisionId) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM grow_guides.guide g JOIN grow_guides.revision r ON r.guide_id = g.id
                    WHERE g.slug = :slug AND r.id = :revision AND g.published_revision_id IS NOT NULL
                      AND r.withdrawn_at IS NULL
                )
                """).param("slug", slug).param("revision", revisionId).query(Boolean.class).single();
    }

    public Optional<Revision> lockAvailableRevision(String slug, int version) {
        return jdbc.sql(REVISION + """
                WHERE g.slug = :slug AND r.version = :version AND g.published_revision_id IS NOT NULL
                  AND r.withdrawn_at IS NULL
                FOR SHARE OF g, r
                """).param("slug", slug).param("version", version)
                .query((rs, index) -> revision(rs)).optional();
    }

    public Optional<Revision> lockAvailableRevision(long guideId, long revisionId) {
        return jdbc.sql(REVISION + """
                WHERE g.id = :guide AND r.id = :revision AND g.published_revision_id IS NOT NULL
                  AND r.withdrawn_at IS NULL
                FOR SHARE OF g, r
                """).param("guide", guideId).param("revision", revisionId)
                .query((rs, index) -> revision(rs)).optional();
    }

    public Optional<Revision> revision(long id) {
        return revision(id, false);
    }

    public Optional<Revision> revision(long id, boolean lock) {
        return jdbc.sql(REVISION + "WHERE r.id = :id" + (lock ? " FOR SHARE OF r" : "")).param("id", id)
                .query((rs, index) -> revision(rs)).optional();
    }

    public List<GuideStep> steps(long revisionId) {
        return jdbc.sql("SELECT id, title, body FROM grow_guides.step WHERE revision_id = :id ORDER BY position")
                .param("id", revisionId).query((rs, index) ->
                        new GuideStep(rs.getLong("id"), rs.getString("title"), rs.getString("body"))).list();
    }

    public Page<PlanSummary> plans(long owner, Pageable page) {
        var rows = jdbc.sql("""
                SELECT p.id, p.name, r.fields->>'title' AS title, r.withdrawn_at IS NULL AS available,
                       (SELECT count(*) FROM grow_guides.step s WHERE s.revision_id = p.revision_id) AS step_count,
                       (SELECT count(*) FROM grow_guides.progress c WHERE c.plan_id = p.id) AS completed_count
                FROM grow_guides.plan p JOIN grow_guides.revision r ON r.id = p.revision_id
                WHERE p.owner_id = :owner
                ORDER BY p.id DESC LIMIT :size OFFSET :offset
                """).param("owner", owner).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query((rs, index) -> {
                    boolean available = rs.getBoolean("available");
                    return new PlanSummary(rs.getLong("id"), available ? rs.getString("name") : "Unavailable guide",
                            available ? rs.getString("title") : "Unavailable guide",
                            available ? rs.getInt("completed_count") : 0, available ? rs.getInt("step_count") : 0, available);
                }).list();
        return PageableExecutionUtils.getPage(rows, page, () ->
                jdbc.sql("SELECT count(*) FROM grow_guides.plan WHERE owner_id = :owner")
                        .param("owner", owner).query(Long.class).single());
    }

    public Optional<SavedPlan> plan(long owner, long planId, boolean lock) {
        return jdbc.sql(PLAN + "p.id = :plan" + (lock ? " FOR UPDATE OF p" : ""))
                .param("owner", owner).param("plan", planId).query((rs, index) -> plan(rs)).optional();
    }

    public Optional<SavedPlan> plan(long owner, UUID key) {
        return jdbc.sql(PLAN + "p.request_key = :key").param("owner", owner).param("key", key)
                .query((rs, index) -> plan(rs)).optional();
    }

    public Optional<Long> insertPlan(long owner, long revision, UUID key, String name, List<Long> importedSteps) {
        return jdbc.sql("""
                INSERT INTO grow_guides.plan (owner_id, revision_id, request_key, name, imported_steps)
                VALUES (:owner, :revision, :key, :name, CAST(:imported AS jsonb))
                ON CONFLICT (owner_id, request_key) DO NOTHING RETURNING id
                """).param("owner", owner).param("revision", revision).param("key", key).param("name", name)
                .param("imported", importedSteps == null ? null : write(importedSteps), java.sql.Types.VARCHAR).query(Long.class).optional();
    }

    public List<Long> completed(long planId) {
        return jdbc.sql("SELECT step_id FROM grow_guides.progress WHERE plan_id = :plan ORDER BY step_id")
                .param("plan", planId).query(Long.class).list();
    }

    public void setComplete(long planId, long revision, long step, boolean completed) {
        if (completed) {
            jdbc.sql("""
                    INSERT INTO grow_guides.progress (plan_id, revision_id, step_id) VALUES (:plan, :revision, :step)
                    ON CONFLICT (plan_id, step_id) DO NOTHING
                    """).param("plan", planId).param("revision", revision).param("step", step).update();
        } else {
            jdbc.sql("DELETE FROM grow_guides.progress WHERE plan_id = :plan AND step_id = :step")
                    .param("plan", planId).param("step", step).update();
        }
    }

    public Page<StaffGuideSummary> staffGuides(Pageable page) {
        var rows = jdbc.sql("""
                SELECT g.id, g.slug, g.published_revision_id, g.draft IS NOT NULL AS has_draft,
                       coalesce(g.draft->'fields'->>'title', latest.fields->>'title', g.slug) AS title
                FROM grow_guides.guide g
                LEFT JOIN LATERAL (SELECT fields FROM grow_guides.revision WHERE guide_id = g.id
                                   ORDER BY version DESC LIMIT 1) latest ON true
                ORDER BY g.id DESC LIMIT :size OFFSET :offset
                """).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query((rs, index) -> new StaffGuideSummary(rs.getLong("id"), rs.getString("slug"),
                        rs.getString("title"), rs.getObject("published_revision_id", Long.class),
                        rs.getBoolean("has_draft"))).list();
        return PageableExecutionUtils.getPage(rows, page, () ->
                jdbc.sql("SELECT count(*) FROM grow_guides.guide").query(Long.class).single());
    }

    public Optional<EditorialGuide> staffGuide(long id, boolean lock) {
        return jdbc.sql("""
                SELECT id, slug, published_revision_id, draft_version, draft FROM grow_guides.guide WHERE id = :id
                """ + (lock ? " FOR UPDATE" : "")).param("id", id).query((rs, index) ->
                new EditorialGuide(rs.getLong("id"), rs.getString("slug"),
                        rs.getObject("published_revision_id", Long.class), rs.getLong("draft_version"),
                        read(rs.getString("draft"), GuideDraft.class)))
                .optional();
    }

    public List<StaffRevision> staffRevisions(long id) {
        return jdbc.sql("""
                SELECT id, version, fields->>'title' AS title, withdrawn_at IS NOT NULL AS withdrawn
                FROM grow_guides.revision WHERE guide_id = :id ORDER BY version DESC
                """).param("id", id).query((rs, index) -> new StaffRevision(rs.getLong("id"), rs.getInt("version"),
                rs.getString("title"), rs.getBoolean("withdrawn"))).list();
    }

    public Optional<Long> createDraft(String slug, GuideDraft draft) {
        return jdbc.sql("""
                INSERT INTO grow_guides.guide (slug, draft) VALUES (:slug, CAST(:draft AS jsonb))
                ON CONFLICT (slug) DO NOTHING RETURNING id
                """).param("slug", slug).param("draft", write(draft)).query(Long.class).optional();
    }

    public void saveDraft(long guideId, GuideDraft draft) {
        jdbc.sql("UPDATE grow_guides.guide SET draft = CAST(:draft AS jsonb), draft_version = draft_version + 1 WHERE id = :id")
                .param("id", guideId).param("draft", write(draft)).update();
    }

    public long publish(long guideId, GuideDraft draft, String searchText) {
        long revision = jdbc.sql("""
                INSERT INTO grow_guides.revision (guide_id, version, fields, search_text)
                SELECT :id, coalesce(max(version), 0) + 1, CAST(:fields AS jsonb), :search
                FROM grow_guides.revision WHERE guide_id = :id RETURNING id
                """).param("id", guideId).param("fields", write(draft.fields())).param("search", searchText)
                .query(Long.class).single();
        int position = 0;
        for (StepInput step : draft.steps()) {
            jdbc.sql("""
                    INSERT INTO grow_guides.step (revision_id, position, title, body) VALUES (:revision, :position, :title, :body)
                    """).param("revision", revision).param("position", ++position).param("title", step.title())
                    .param("body", step.body()).update();
        }
        jdbc.sql("UPDATE grow_guides.guide SET published_revision_id = :revision, draft = NULL WHERE id = :id")
                .param("id", guideId).param("revision", revision).update();
        return revision;
    }

    public void unpublish(long guideId) {
        jdbc.sql("UPDATE grow_guides.guide SET published_revision_id = NULL WHERE id = :id").param("id", guideId).update();
    }

    public boolean withdraw(long guideId, long revisionId) {
        int changed = jdbc.sql("""
                UPDATE grow_guides.revision SET withdrawn_at = coalesce(withdrawn_at, now())
                WHERE guide_id = :id AND id = :revision
                """).param("id", guideId).param("revision", revisionId).update();
        jdbc.sql("""
                UPDATE grow_guides.guide SET published_revision_id = NULL
                WHERE id = :id AND published_revision_id = :revision
                """).param("id", guideId).param("revision", revisionId).update();
        return changed > 0;
    }

    public static GuideSummary summary(long guideId, String slug, GuideFields fields) {
        return new GuideSummary(guideId, slug, fields.title(), fields.language(), fields.kind(),
                fields.group(), fields.summary(), fields.setups());
    }

    private Revision revision(ResultSet rs) throws SQLException {
        return new Revision(rs.getLong("guide_id"), rs.getString("slug"), rs.getLong("revision_id"),
                rs.getInt("version"), fields(rs), rs.getBoolean("withdrawn"));
    }

    private GuideFields fields(ResultSet rs) throws SQLException {
        return read(rs.getString("fields"), GuideFields.class);
    }

    private <T> T read(String raw, Class<T> type) {
        if (raw == null) return null;
        try {
            return json.readValue(raw, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not read stored guide content", ex);
        }
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize guide content", ex);
        }
    }

    private SavedPlan plan(ResultSet rs) throws SQLException {
        Long[] imported = read(rs.getString("imported_steps"), Long[].class);
        return new SavedPlan(rs.getLong("id"), rs.getString("name"), rs.getLong("revision_id"),
                imported == null ? null : List.of(imported));
    }

    private static String enumName(Enum<?> value) {
        return value == null ? "" : value.name();
    }
}
