package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowGuideStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GrowGuideStepRepository extends JpaRepository<GrowGuideStep, Long> {

    Optional<GrowGuideStep> findByIdAndRevisionId(long id, long revisionId);

    Optional<GrowGuideStep> findByIdAndRevisionGuideIdAndRevisionWithdrawnAtIsNull(long id, long guideId);

    List<GrowGuideStep> findByRevisionIdOrderByPosition(long revisionId);
}
