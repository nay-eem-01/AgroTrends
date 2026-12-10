package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowPlanProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GrowPlanProgressRepository extends JpaRepository<GrowPlanProgress, Long> {

    boolean existsByPlanIdAndStepId(long planId, long stepId);

    void deleteByPlanIdAndStepId(long planId, long stepId);

    @Query("SELECT p.step.id FROM GrowPlanProgress p WHERE p.plan.id = :planId ORDER BY p.step.id")
    List<Long> findCompletedStepIds(long planId);
}
