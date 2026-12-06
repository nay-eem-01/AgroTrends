package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowGuideStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GrowGuideStepRepository extends JpaRepository<GrowGuideStep, Long> {

    List<GrowGuideStep> findByRevisionIdOrderByPosition(long revisionId);
}
