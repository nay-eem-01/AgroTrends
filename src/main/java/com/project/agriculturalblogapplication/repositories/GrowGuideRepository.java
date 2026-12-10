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
    Optional<GrowGuide> findForUpdateByIdAndDeletedAtIsNull(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GrowGuide> findForUpdateBySlug(String slug);

    Optional<GrowGuide> findByIdAndDeletedAtIsNull(long id);

    Optional<GrowGuide> findBySlugAndPublishedRevisionIsNotNull(String slug);

    Page<GrowGuide> findByDeletedAtIsNullOrderByIdDesc(Pageable page);

    boolean existsBy();

    // A database lock covers the empty check and insert across simultaneous application starts.
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(60420261204) AS text)", nativeQuery = true)
    String lockCatalogSeed();
}
