package com.project.agriculturalblogapplication.repositories;

import com.project.agriculturalblogapplication.entities.User;
import com.project.agriculturalblogapplication.enums.RoleType;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Activity;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.AiAnswer;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Answer;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Badge;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Question;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public interface LaunchMetricsRepository extends Repository<User, Long> {

    @Query("""
            SELECT q.id, q.user.id, q.creationDate FROM Question q
            WHERE q.creationDate >= :from AND q.hidden = false
            """)
    List<Question> visibleQuestionsSince(LocalDateTime from);

    @Query("""
            SELECT a.question.id, a.user.id, a.creationDate FROM Answer a
            WHERE a.parentAnswer IS NULL AND a.user.id <> a.question.user.id
              AND a.question.creationDate >= :from
            """)
    List<Answer> answersFromOtherMembers(LocalDateTime from);

    @Query("SELECT a.user.id, a.creationDate FROM Answer a WHERE a.creationDate >= :from")
    List<Activity> answerActivitySince(LocalDateTime from);

    @Query("""
            SELECT a.question.user.id, a.creationDate, a.status, a.reviewedAt, r.id
            FROM QuestionAiAnswer a LEFT JOIN a.reviewedBy r
            WHERE a.creationDate >= :from AND a.question.hidden = false
            """)
    List<AiAnswer> aiAnswersSince(LocalDateTime from);

    @Query("SELECT b.user.id, b.creationDate, b.revokedAt FROM ExpertBadge b")
    List<Badge> expertBadges();

    @Query("SELECT u.id, u.creationDate FROM User u WHERE u.creationDate >= :from")
    List<Activity> signUpsSince(LocalDateTime from);

    @Query("SELECT DISTINCT u.id FROM User u JOIN u.roles r WHERE r.roleType IN :types")
    Set<Long> usersWithRoleTypes(List<RoleType> types);
}
