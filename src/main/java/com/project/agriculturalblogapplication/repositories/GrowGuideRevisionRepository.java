package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowGuideRevision;
import com.project.agriculturalblogapplication.model.GuideFields;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface GrowGuideRevisionRepository extends JpaRepository<GrowGuideRevision, Long> {

    @Query("""
            SELECT g.id AS guideId, g.slug AS slug, r.fields AS fields
            FROM GrowGuideRevision r JOIN r.guide g
            WHERE g.publishedRevisionId = r.id AND r.withdrawnAt IS NULL
              AND (:kind = '' OR cast(function('jsonb_extract_path_text', r.fields, 'kind') AS String) = :kind)
              AND (:guideGroup = '' OR cast(function('jsonb_extract_path_text', r.fields, 'group') AS String) = :guideGroup)
              AND (:setup = '' OR function('jsonb_exists', function('jsonb_extract_path', r.fields, 'setups'), :setup) = TRUE)
              AND (:query = '' OR locate(:query, r.searchText) > 0)
            ORDER BY lower(cast(function('jsonb_extract_path_text', r.fields, 'title') AS String)), g.slug
            """)
    Page<PublishedGuide> findPublished(String kind, String guideGroup, String setup, String query, Pageable page);

    @Query(value = """
            SELECT DISTINCT r.fields->>'kind' AS kind, r.fields->>'group' AS "guideGroup"
            FROM grow_guides.guide g JOIN grow_guides.revision r ON r.id = g.published_revision_id
            WHERE r.withdrawn_at IS NULL
            """, nativeQuery = true)
    List<PublishedGroup> findPublishedGroups();

    @Query("""
            SELECT r FROM GrowGuideRevision r JOIN FETCH r.guide g
            WHERE g.slug = :slug AND g.publishedRevisionId = r.id AND r.withdrawnAt IS NULL
            """)
    Optional<GrowGuideRevision> findPublishedBySlug(String slug);

    boolean existsByGuideSlugAndIdAndGuidePublishedRevisionIdIsNotNullAndWithdrawnAtIsNull(String slug, long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuideRevision> findForReadById(Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuideRevision> findForReadByGuideIdAndVersionAndWithdrawnAtIsNull(long guideId, int version);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuideRevision> findForReadByGuideIdAndIdAndWithdrawnAtIsNull(long guideId, long id);

    Optional<GrowGuideRevision> findByGuideIdAndId(long guideId, long id);

    List<GrowGuideRevision> findByGuideIdOrderByVersionDesc(long guideId);

    @Query("SELECT coalesce(max(r.version), 0) FROM GrowGuideRevision r WHERE r.guide.id = :guideId")
    int latestVersion(long guideId);

    interface PublishedGuide {
        long getGuideId();
        String getSlug();
        GuideFields getFields();
    }

    interface PublishedGroup {
        String getKind();
        String getGuideGroup();
    }
}
