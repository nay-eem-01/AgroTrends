package com.project.agriculturalblogapplication.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static com.project.agriculturalblogapplication.constatnt.ErrorCode.*;
import static com.project.agriculturalblogapplication.guides.GrowGuideModels.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrowGuideService {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public Page<GuideSummary> guides(Category category, Pageable page) {
        String where = category == null ? "" : " WHERE category = :category";
        var rows = jdbc.sql("""
                SELECT slug, title, category, summary FROM published_grow_guides
                """ + where + " ORDER BY lower(title), slug LIMIT :size OFFSET :offset");
        var count = jdbc.sql("SELECT count(*) FROM published_grow_guides" + where);
        if (category != null) {
            rows.param("category", category.name());
            count.param("category", category.name());
        }
        var guides = rows.param("size", page.getPageSize()).param("offset", page.getOffset())
                .query((rs, index) -> guideSummary(rs)).list();
        return PageableExecutionUtils.getPage(guides, page, () -> count.query(Long.class).single());
    }

    public GuideDetail guide(String slug) {
        return jdbc.sql("SELECT * FROM published_grow_guides WHERE slug = :slug")
                .param("slug", slug)
                .query((rs, index) -> guideDetail(rs)).optional()
                .orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_GUIDE_NOT_FOUND));
    }

    public Page<PlanSummary> plans(long owner, Pageable page) {
        var plans = jdbc.sql("""
                SELECT p.id, p.name, g.title,
                       jsonb_array_length(g.content->'steps') AS step_count,
                       (SELECT count(*) FROM grow_plan_progress s WHERE s.plan_id = p.id) AS completed_count
                FROM grow_plans p JOIN grow_guide_revisions g ON g.id = p.revision_id
                WHERE p.owner_id = :owner
                ORDER BY p.id DESC LIMIT :size OFFSET :offset
                """)
                .param("owner", owner).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query((rs, index) -> new PlanSummary(rs.getLong("id"), rs.getString("name"),
                        rs.getString("title"), rs.getInt("completed_count"), rs.getInt("step_count")))
                .list();
        return PageableExecutionUtils.getPage(plans, page, () ->
                jdbc.sql("SELECT count(*) FROM grow_plans WHERE owner_id = :owner")
                        .param("owner", owner).query(Long.class).single());
    }

    public PlanDetail plan(long owner, long planId) {
        var plan = jdbc.sql("""
                SELECT p.name, g.* FROM grow_plans p JOIN grow_guide_revisions g ON g.id = p.revision_id
                WHERE p.owner_id = :owner AND p.id = :plan
                """)
                .param("owner", owner).param("plan", planId)
                .query((rs, index) -> new PlanDetail(planId, rs.getString("name"), guideDetail(rs), List.of()))
                .optional().orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_PLAN_NOT_FOUND));
        var steps = jdbc.sql("SELECT step_number FROM grow_plan_progress WHERE plan_id = :plan ORDER BY step_number")
                .param("plan", planId).query(Integer.class).list();
        return new PlanDetail(plan.id(), plan.name(), plan.guide(), steps);
    }

    @Transactional
    public PlanDetail save(long owner, SavePlan request) {
        var revision = jdbc.sql("""
                SELECT id, title FROM grow_guide_revisions
                WHERE slug = :slug AND version = :version AND published_at IS NOT NULL
                """)
                .param("slug", request.slug()).param("version", request.version())
                .query((rs, index) -> new PublishedRevision(rs.getLong("id"), rs.getString("title")))
                .optional().orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_GUIDE_NOT_FOUND));
        String name = request.name() == null ? "" : request.name().strip();
        long id = jdbc.sql("""
                INSERT INTO grow_plans (owner_id, revision_id, request_key, name)
                VALUES (:owner, :revision, :key, :name)
                ON CONFLICT (owner_id, request_key) DO UPDATE SET request_key = EXCLUDED.request_key
                WHERE grow_plans.revision_id = EXCLUDED.revision_id AND grow_plans.name = EXCLUDED.name
                RETURNING id
                """)
                .param("owner", owner).param("revision", revision.id()).param("key", request.requestKey())
                .param("name", name.isEmpty() ? revision.title() : name)
                .query(Long.class).optional()
                .orElseThrow(() -> new ApplicationException(HttpStatus.CONFLICT, ERROR_GROW_PLAN_REQUEST_REUSED));
        return plan(owner, id);
    }

    @Transactional
    public PlanDetail complete(long owner, long planId, int step, boolean completed) {
        int stepCount = jdbc.sql("""
                SELECT jsonb_array_length(g.content->'steps')
                FROM grow_plans p JOIN grow_guide_revisions g ON g.id = p.revision_id
                WHERE p.owner_id = :owner AND p.id = :plan
                FOR UPDATE OF p
                """)
                .param("owner", owner).param("plan", planId)
                .query(Integer.class).optional().orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_PLAN_NOT_FOUND));
        if (step < 1 || step > stepCount) {
            throw new ApplicationException(HttpStatus.NOT_FOUND, ERROR_GROW_STEP_NOT_FOUND);
        }
        String sql = completed
                ? """
                INSERT INTO grow_plan_progress (plan_id, step_number) VALUES (:plan, :step)
                ON CONFLICT (plan_id, step_number) DO NOTHING
                """
                : "DELETE FROM grow_plan_progress WHERE plan_id = :plan AND step_number = :step";
        jdbc.sql(sql).param("plan", planId).param("step", step).update();
        return plan(owner, planId);
    }

    private GuideSummary guideSummary(ResultSet rs) throws SQLException {
        return new GuideSummary(rs.getString("slug"), rs.getString("title"),
                Category.valueOf(rs.getString("category")), rs.getString("summary"));
    }

    private GuideDetail guideDetail(ResultSet rs) throws SQLException {
        try {
            return new GuideDetail(guideSummary(rs), rs.getInt("version"),
                    json.readValue(rs.getString("content"), GuideContent.class));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid grow guide content", ex);
        }
    }

    private record PublishedRevision(long id, String title) {}
}
