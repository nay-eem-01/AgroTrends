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
            WHERE g.publishedRevision.id = r.id AND r.withdrawnAt IS NULL
              AND (:kind = '' OR cast(function('jsonb_extract_path_text', r.fields, 'kind') AS String) = :kind)
              AND (:guideGroup = '' OR cast(function('jsonb_extract_path_text', r.fields, 'group') AS String) = :guideGroup)
              AND (:setup = '' OR function('jsonb_exists', function('jsonb_extract_path', r.fields, 'setups'), :setup) = TRUE)
              AND (:query = '' OR locate(:query, r.searchText) > 0)
            ORDER BY lower(cast(function('jsonb_extract_path_text', r.fields, 'title') AS String)), g.slug
            """)
    Page<PublishedGuide> findPublished(String kind, String guideGroup, String setup, String query, Pageable page);

    @Query("""
            SELECT DISTINCT cast(function('jsonb_extract_path_text', r.fields, 'kind') AS String) AS kind,
                            cast(function('jsonb_extract_path_text', r.fields, 'group') AS String) AS guideGroup
            FROM GrowGuideRevision r
            WHERE r.guide.publishedRevision.id = r.id AND r.withdrawnAt IS NULL
            """)
    List<PublishedGroup> findPublishedGroups();

    boolean existsByGuideSlugAndIdAndGuidePublishedRevisionIsNotNullAndWithdrawnAtIsNull(String slug, long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<GrowGuideRevision> findForReadById(Long id);

    Optional<GrowGuideRevision> findByGuideIdAndIdAndWithdrawnAtIsNull(long guideId, long id);

    Optional<GrowGuideRevision> findByGuideIdAndId(long guideId, long id);

    Optional<GrowGuideRevision> findByGuideIdAndIdAndGuideDeletedAtIsNull(long guideId, long id);

    List<GrowGuideRevision> findByGuideIdOrderByVersionDesc(long guideId);

    Optional<GrowGuideRevision> findFirstByGuideIdOrderByVersionDesc(long guideId);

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
