package com.project.agriculturalblogapplication.service;

import com.project.agriculturalblogapplication.constatnt.AppConstants;
import com.project.agriculturalblogapplication.enums.AiAnswerStatus;
import com.project.agriculturalblogapplication.enums.RoleType;
import com.project.agriculturalblogapplication.model.response.LaunchWeekResponse;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Activity;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.AiAnswer;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Answer;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Badge;
import com.project.agriculturalblogapplication.model.LaunchMetricRows.Question;
import com.project.agriculturalblogapplication.repositories.LaunchMetricsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The numbers the week-8 go / stop rests on (PLAN §6), from the existing tables. Each query covers the whole range;
 * the weeks are bucketed here. Hidden questions are left out; deleted ones are already gone.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LaunchMetricsService {

    static final Duration HUMAN_ANSWER_WINDOW = Duration.ofHours(24);
    static final Duration AI_REVIEW_WINDOW = Duration.ofHours(48);

    private final LaunchMetricsRepository repository;

    /** The last {@code weeks} weeks, newest first; the current one is partial. */
    public List<LaunchWeekResponse> weeks(int weeks) {
        int count = Math.max(1, Math.min(weeks, 52));
        LocalDate thisMonday = LocalDate.now(AppConstants.APP_ZONE).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstMonday = thisMonday.minusWeeks(count - 1L);
        LocalDateTime from = serverTime(firstMonday);
        LocalDateTime now = LocalDateTime.now();

        Facts facts = new Facts(repository.visibleQuestionsSince(from), repository.answersFromOtherMembers(from),
                repository.answerActivitySince(from), repository.aiAnswersSince(from), repository.expertBadges(),
                repository.signUpsSince(from), repository.usersWithRoleTypes(List.of(RoleType.ADMIN, RoleType.SUPER_ADMIN)));

        List<LaunchWeekResponse> rows = new ArrayList<>();
        for (LocalDate monday = thisMonday; !monday.isBefore(firstMonday); monday = monday.minusWeeks(1)) {
            LocalDateTime start = serverTime(monday);
            LocalDateTime end = serverTime(monday.plusWeeks(1));
            boolean partial = end.isAfter(now);
            LaunchWeekResponse staff = facts.week(monday, partial, start, end, true, null);
            rows.add(facts.week(monday, partial, start, end, false, staff));
        }
        return rows;
    }

    /** Midnight in Bangladesh as the server's local time, which is how creation dates are stored. */
    private static LocalDateTime serverTime(LocalDate day) {
        return day.atStartOfDay(AppConstants.APP_ZONE).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    record Facts(List<Question> questions, List<Answer> humanAnswers, List<Activity> answerActivity,
                 List<AiAnswer> aiAnswers, List<Badge> badges, List<Activity> signUps, Set<Long> staff) {

        /** One week's row, counting everyone's activity or only staff's. */
        LaunchWeekResponse week(LocalDate monday, boolean partial, LocalDateTime start, LocalDateTime end,
                                boolean staffOnly, LaunchWeekResponse staffActivity) {
            Predicate<Long> by = staffOnly ? staff::contains : userId -> true;
            Predicate<LocalDateTime> inWeek = time -> !time.isBefore(start) && time.isBefore(end);

            Set<Long> askers = new HashSet<>();
            Map<Long, LocalDateTime> askedAt = new HashMap<>();
            for (Question q : questions) {
                if (inWeek.test(q.createdAt())) {
                    askedAt.put(q.questionId(), q.createdAt());
                    if (by.test(q.askerId())) {
                        askers.add(q.askerId());
                    }
                }
            }
            Set<Long> answerers = new HashSet<>();
            for (Activity a : answerActivity) {
                if (inWeek.test(a.createdAt()) && by.test(a.userId())) {
                    answerers.add(a.userId());
                }
            }
            Set<Long> members = new HashSet<>(askers);
            members.addAll(answerers);

            // Everyone: questions asked by anyone, answered by anyone. Staff: questions staff asked, and questions
            // whose answer within 24 hours came from staff.
            long questionCount = !staffOnly ? askedAt.size() : questions.stream()
                    .filter(q -> askedAt.containsKey(q.questionId()) && by.test(q.askerId())).count();
            Set<Long> answeredInTime = new HashSet<>();
            for (Answer a : humanAnswers) {
                LocalDateTime asked = askedAt.get(a.questionId());
                if (asked != null && by.test(a.authorId())
                        && !a.createdAt().isAfter(asked.plus(HUMAN_ANSWER_WINDOW))) {
                    answeredInTime.add(a.questionId());
                }
            }

            long ai = 0;
            long reviewedInTime = 0;
            for (AiAnswer a : aiAnswers) {
                LocalDateTime created = a.createdAt();
                if (!inWeek.test(created)) {
                    continue;
                }
                if (by.test(a.askerId())) {
                    ai++;
                }
                LocalDateTime reviewedAt = a.reviewedAt();
                boolean checked = a.status() == AiAnswerStatus.CONFIRMED || a.status() == AiAnswerStatus.CORRECTED;
                if (checked && reviewedAt != null && !reviewedAt.isAfter(created.plus(AI_REVIEW_WINDOW))
                        && (!staffOnly || (a.reviewerId() != null && by.test(a.reviewerId())))) {
                    reviewedInTime++;
                }
            }

            Set<Long> experts = new HashSet<>();
            for (Badge b : badges) {
                LocalDateTime revoked = b.revokedAt();
                if (b.grantedAt().isBefore(end) && (revoked == null || !revoked.isBefore(end)) && by.test(b.expertId())) {
                    experts.add(b.expertId());
                }
            }
            long newMembers = signUps.stream()
                    .filter(u -> inWeek.test(u.createdAt()) && by.test(u.userId())).count();

            return new LaunchWeekResponse(monday, partial, askers.size(), answerers.size(), members.size(), questionCount,
                    answeredInTime.size(), ai, reviewedInTime, experts.size(), newMembers, staffActivity);
        }
    }
}
