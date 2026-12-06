package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowGuide;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface GrowGuideRepository extends JpaRepository<GrowGuide, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GrowGuide> findForUpdateById(Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuide> findForReadByIdAndPublishedRevisionIdIsNotNull(Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuide> findForReadBySlugAndPublishedRevisionIdIsNotNull(String slug);

    @Query(value = """
            SELECT g.id AS id, g.slug AS slug, g.published_revision_id AS "publishedRevisionId",
                   g.draft IS NOT NULL AS "hasDraft",
                   coalesce(g.draft->'fields'->>'title', latest.fields->>'title', g.slug) AS title
            FROM grow_guides.guide g
            LEFT JOIN LATERAL (SELECT r.fields FROM grow_guides.revision r WHERE r.guide_id = g.id
                               ORDER BY r.version DESC LIMIT 1) latest ON true
            ORDER BY g.id DESC
            """, countQuery = "SELECT count(*) FROM grow_guides.guide", nativeQuery = true)
    Page<StaffGuideRow> findStaffGuides(Pageable page);

    interface StaffGuideRow {
        long getId();
        String getSlug();
        String getTitle();
        Long getPublishedRevisionId();
        boolean getHasDraft();
    }
}
