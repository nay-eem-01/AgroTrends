package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowPlan;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface GrowPlanRepository extends JpaRepository<GrowPlan, Long> {

    Optional<GrowPlan> findByOwnerIdAndId(long ownerId, long id);

    Optional<GrowPlan> findByOwnerIdAndRequestKey(long ownerId, UUID requestKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GrowPlan> findForUpdateByOwnerIdAndId(long ownerId, long id);

    @Modifying
    @Query(value = """
            INSERT INTO grow_guides.plan (owner_id, revision_id, request_key, name, imported_steps)
            VALUES (:ownerId, :revisionId, :requestKey, :name, CAST(:importedSteps AS jsonb))
            ON CONFLICT (owner_id, request_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(long ownerId, long revisionId, UUID requestKey, String name, String importedSteps);

    @Query(value = """
            SELECT p.id AS id, p.name AS name, r.fields->>'title' AS title,
                   r.withdrawn_at IS NULL AS available,
                   (SELECT count(*) FROM grow_guides.step s WHERE s.revision_id = p.revision_id) AS "stepCount",
                   (SELECT count(*) FROM grow_guides.progress c WHERE c.plan_id = p.id) AS "completedCount"
            FROM grow_guides.plan p JOIN grow_guides.revision r ON r.id = p.revision_id
            WHERE p.owner_id = :ownerId
            ORDER BY p.id DESC
            """, countQuery = "SELECT count(*) FROM grow_guides.plan WHERE owner_id = :ownerId", nativeQuery = true)
    Page<PlanRow> findSummariesByOwner(long ownerId, Pageable page);

    interface PlanRow {
        long getId();
        String getName();
        String getTitle();
        boolean getAvailable();
        int getStepCount();
        int getCompletedCount();
    }
}
