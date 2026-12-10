package com.project.agriculturalblogapplication.service;

import com.project.agriculturalblogapplication.util.CommonUtils;
import com.project.agriculturalblogapplication.constatnt.ErrorCode;
import com.project.agriculturalblogapplication.exceptionHandler.ApplicationException;
import com.project.agriculturalblogapplication.entities.Answer;
import com.project.agriculturalblogapplication.entities.Category;
import com.project.agriculturalblogapplication.entities.Question;
import com.project.agriculturalblogapplication.entities.User;
import com.project.agriculturalblogapplication.events.AnswerChanged;
import com.project.agriculturalblogapplication.enums.NotificationTarget;
import com.project.agriculturalblogapplication.enums.NotificationType;
import com.project.agriculturalblogapplication.notification.NotificationMessage;
import com.project.agriculturalblogapplication.notification.NotificationPublisher;
import com.project.agriculturalblogapplication.model.request.CreateAnswerRequest;
import com.project.agriculturalblogapplication.model.request.ReplyToAnswerRequest;
import com.project.agriculturalblogapplication.model.request.UpdateAnswerRequest;
import com.project.agriculturalblogapplication.model.AuthorStanding;
import com.project.agriculturalblogapplication.model.response.AnswerResponse;
import com.project.agriculturalblogapplication.model.response.UserAnswerResponse;
import com.project.agriculturalblogapplication.repositories.AnswerRepository;
import com.project.agriculturalblogapplication.repositories.QuestionAiAnswerRepository;
import com.project.agriculturalblogapplication.security.service.AuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnswerService {

    private final ImageCleanup imageCleanup;

    private final QuestionService questionService;

    private final UserService userService;

    private final AuthorizationService authorizationService;

    private final AnswerRepository answerRepository;

    private final QuestionAiAnswerRepository aiAnswerRepository;

    private final ReputationService reputationService;

    private final ApplicationEventPublisher eventPublisher;

    private final NotificationPublisher notificationPublisher;

    @Transactional
    public AnswerResponse create(CreateAnswerRequest request, String lang) {
        Question question = questionService.findByIdWithException(request.getQuestionId());

        User user = userService.findByIdWithException(authorizationService.currentUserId(lang), lang);

        Answer answer = new Answer();
        answer.setContent(request.getContent());
        answer.setUser(user);
        answer.setQuestion(question);
        answer = answerRepository.save(answer);
        eventPublisher.publishEvent(new AnswerChanged(answer.getId()));
        notificationPublisher.publish(new NotificationMessage(question.getUser().getId(), user.getId(),
                NotificationType.ANSWER_ON_YOUR_QUESTION, NotificationTarget.QUESTION, question.getId()));

        return mapToAnswerResponse(answer);
    }

    @Transactional
    public AnswerResponse update(UpdateAnswerRequest request, String lang) {
        Answer answer = findByIdWithException(request.getAnswerId());
        authorizationService.assertOwnerOrAdmin(answer.getUser().getId(), lang);
        imageCleanup.consider(answer.getContent());
        answer.setContent(request.getContent());
        answer = answerRepository.save(answer);
        eventPublisher.publishEvent(new AnswerChanged(answer.getId()));

        return mapToAnswerResponse(answer);
    }

    @Transactional
    public void delete(Long answerId, String lang) {
        Answer answer = findIncludingHidden(answerId);
        authorizationService.assertOwnerOrAdmin(answer.getUser().getId(), lang);
        remove(answer);
    }

    /**
     * Deletes after a moderator confirmed reports about it; the authorization is the moderation endpoint's.
     * Package-private: only ModerationService may skip the owner-or-admin check.
     */
    @Transactional
    void removeForModeration(Long answerId) {
        remove(findIncludingHidden(answerId));
    }

    Optional<Answer> findIncludingHiddenById(Long id) {
        return answerRepository.findById(id);
    }

    // Hidden answers can still be deleted, by their author or a moderator confirming the reports.
    private Answer findIncludingHidden(Long answerId) {
        return findIncludingHiddenById(answerId).orElseThrow(() ->
                new ApplicationException(HttpStatus.NOT_FOUND, ErrorCode.ERROR_ANSWER_NOT_FOUND));
    }

    private void remove(Answer answer) {
        // The loaded question must not point at a deleted row when the session flushes. The answer's reputation
        // events go with it (ON DELETE CASCADE), so nothing is written to the ledger here.
        if (isAccepted(answer)) {
            answer.getQuestion().setAcceptedAnswer(null);
        }
        aiAnswerRepository.reopenCorrectedBy(answer.getId());
        imageCleanup.consider(answer.getContent());
        imageCleanup.answerReplies(answer.getId());
        answerRepository.delete(answer);
        eventPublisher.publishEvent(new AnswerChanged(answer.getId()));
    }

    /** Direct answers (replies come from viewReplies): the accepted one first, then highest score, then oldest. */
    // One persistence context, so the answers reuse the question loaded for the 404 check instead of loading it again.
    @Transactional(readOnly = true)
    public List<AnswerResponse> getAllByQuestionId(Long questionId) {
        questionService.findByIdWithException(questionId);
        return mapToAnswerResponses(answerRepository.findByQuestionIdAndParentAnswerIsNullAndHiddenFalse(questionId).stream()
                .sorted(Comparator.comparing((Answer answer) -> !isAccepted(answer))
                        .thenComparing(Answer::getScore, Comparator.reverseOrder())
                        .thenComparing(Answer::getId))
                .toList());
    }

    /** The asker marks an answer as the one that solved the question, replacing any earlier pick. */
    @Transactional
    public AnswerResponse accept(Long answerId, String lang) {
        Answer answer = findByIdWithException(answerId);
        assertAsker(answer.getQuestion(), lang);
        if (answer.getParentAnswer() != null) {
            throw new ApplicationException(HttpStatus.BAD_REQUEST, ErrorCode.ERROR_CANNOT_ACCEPT_REPLY, lang);
        }
        Answer previous = answer.getQuestion().getAcceptedAnswer();
        if (!isAccepted(answer)) {
            if (previous != null) {
                reputationService.unaccepted(previous);
                eventPublisher.publishEvent(new AnswerChanged(previous.getId()));
            }
            answer.getQuestion().setAcceptedAnswer(answer);
            reputationService.accepted(answer);
            eventPublisher.publishEvent(new AnswerChanged(answer.getId()));
            notificationPublisher.publish(new NotificationMessage(answer.getUser().getId(), answer.getQuestion().getUser().getId(),
                    NotificationType.ANSWER_ACCEPTED, NotificationTarget.QUESTION, answer.getQuestion().getId()));
        }
        return mapToAnswerResponse(answer);
    }

    /** The asker takes back their accept; a no-op when this answer is not the accepted one. */
    @Transactional
    public AnswerResponse unaccept(Long answerId, String lang) {
        Answer answer = findByIdWithException(answerId);
        assertAsker(answer.getQuestion(), lang);
        if (isAccepted(answer)) {
            answer.getQuestion().setAcceptedAnswer(null);
            reputationService.unaccepted(answer);
            eventPublisher.publishEvent(new AnswerChanged(answer.getId()));
        }
        return mapToAnswerResponse(answer);
    }

    private void assertAsker(Question question, String lang) {
        if (!question.getUser().getId().equals(authorizationService.currentUserId(lang))) {
            throw new ApplicationException(HttpStatus.FORBIDDEN, ErrorCode.ERROR_ONLY_ASKER_CAN_ACCEPT, lang);
        }
    }

    /** A user's public answers for their profile, newest first. */
    @Transactional(readOnly = true)
    public Page<UserAnswerResponse> getAllByUser(Long userId, int pageNo, int pageSize, String lang) {
        userService.findByIdWithException(userId, lang);
        return answerRepository.findAllByUserIdAndParentAnswerIsNullAndHiddenFalseAndQuestionHiddenFalse(userId,
                        CommonUtils.clampedPageable(pageNo, pageSize, Sort.by(Sort.Direction.DESC, "creationDate")))
                .map(answer -> new UserAnswerResponse(answer.getId(), answer.getQuestion().getId(),
                        answer.getQuestion().getTitle(), answer.getContent(), answer.getScore(), isAccepted(answer),
                        CommonUtils.toInstant(answer.getCreationDate())));
    }

    public long countPublicByUser(Long userId) {
        return answerRepository.countByUserIdAndParentAnswerIsNullAndHiddenFalseAndQuestionHiddenFalse(userId);
    }

    public long countAcceptedByUser(Long userId) {
        return answerRepository.countAcceptedByUserId(userId);
    }

    private static boolean isAccepted(Answer answer) {
        Answer accepted = answer.getQuestion().getAcceptedAnswer();
        return accepted != null && accepted.getId().equals(answer.getId());
    }

    @Transactional
    public AnswerResponse replyToAnswer(ReplyToAnswerRequest request, String lang) {
        Question question = questionService.findByIdWithException(request.getQuestionId());

        User user = userService.findByIdWithException(authorizationService.currentUserId(lang), lang);

        Answer parentAnswer = findByIdWithException(request.getParentAnswerId());

        if (!parentAnswer.getQuestion().getId().equals(request.getQuestionId())) {
            throw new ApplicationException(HttpStatus.BAD_REQUEST, ErrorCode.ERROR_ANSWER_QUESTION_MISMATCH);
        }

        Answer reply = new Answer();
        reply.setContent(request.getContent());
        reply.setUser(user);
        reply.setQuestion(question);
        // Two levels: a reply to a reply joins the same thread under the answer.
        reply.setParentAnswer(parentAnswer.getParentAnswer() == null ? parentAnswer : parentAnswer.getParentAnswer());
        reply = answerRepository.save(reply);
        notificationPublisher.publish(new NotificationMessage(parentAnswer.getUser().getId(), user.getId(),
                NotificationType.ANSWER_REPLY, NotificationTarget.QUESTION, question.getId()));

        return mapToAnswerResponse(reply);
    }

    @Transactional(readOnly = true)
    public List<AnswerResponse> viewReplies(Long parentAnswerId) {
        findByIdWithException(parentAnswerId); // 404 unless the parent answer is visible
        return mapToAnswerResponses(answerRepository.findByParentAnswerIdAndHiddenFalseOrderByIdAsc(parentAnswerId));
    }

    /** Hidden, or on a hidden question or under a hidden answer: a 404, so it cannot be read, edited, accepted or voted on meanwhile. */
    public Answer findByIdWithException(Long answerId) {
        return answerRepository.findById(answerId)
                .filter(answer -> !answer.isHidden() && !answer.getQuestion().isHidden()
                        && (answer.getParentAnswer() == null || !answer.getParentAnswer().isHidden()))
                .orElseThrow(() -> new ApplicationException(HttpStatus.NOT_FOUND, ErrorCode.ERROR_ANSWER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public AnswerResponse findById(Long answerId) {
        return mapToAnswerResponse(findByIdWithException(answerId));
    }


    private AnswerResponse mapToAnswerResponse(Answer answer) {
        return mapToAnswerResponses(List.of(answer)).get(0);
    }

    /** One reputation query and one reply-count query for the whole list. */
    private List<AnswerResponse> mapToAnswerResponses(List<Answer> answers) {
        if (answers.isEmpty()) {
            return List.of();
        }
        Map<Long, AuthorStanding> standings = reputationService.standings(answers.stream().map(a -> a.getUser().getId()).toList());
        Map<Long, Long> replyCounts = answerRepository.replyCounts(answers.stream().map(Answer::getId).toList()).stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return answers.stream().map(answer -> mapToAnswerResponse(answer, standings, replyCounts)).toList();
    }

    private AnswerResponse mapToAnswerResponse(Answer answer, Map<Long, AuthorStanding> standings, Map<Long, Long> replyCounts) {
        AnswerResponse response = new AnswerResponse();
        response.setAnswerId(answer.getId());
        response.setUserId(answer.getUser().getId());
        response.setQuestionId(answer.getQuestion().getId());
        response.setContent(answer.getContent());
        response.setAuthorName(answer.getUser().getName());
        response.setAuthorPhotoUrl(answer.getUser().getAuthorPhotoUrl());
        AuthorStanding author = standings.getOrDefault(answer.getUser().getId(), AuthorStanding.NONE);
        Category topic = answer.getQuestion().getCategory();
        response.setAuthorReputation(author.reputation());
        response.setAuthorBadges(author.badgesIn(topic == null ? null : topic.getId()));
        response.setCreatedAt(CommonUtils.toInstant(answer.getCreationDate()));
        response.setUpdatedAt(CommonUtils.toInstant(answer.getLastModifiedDate()));
        response.setScore(answer.getScore());
        response.setAccepted(isAccepted(answer));
        response.setReplyCount(replyCounts.getOrDefault(answer.getId(), 0L));

        return response;
    }
}
