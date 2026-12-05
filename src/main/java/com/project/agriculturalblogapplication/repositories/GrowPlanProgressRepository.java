package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.GrowPlanProgress;
import com.project.agriculturalblogapplication.entities.GrowPlanProgressId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GrowPlanProgressRepository extends JpaRepository<GrowPlanProgress, GrowPlanProgressId> {

    @Query("SELECT p.id.stepId FROM GrowPlanProgress p WHERE p.id.planId = :planId ORDER BY p.id.stepId")
    List<Long> findCompletedStepIds(long planId);
}
