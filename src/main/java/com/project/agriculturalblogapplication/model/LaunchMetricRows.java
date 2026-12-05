package com.project.agriculturalblogapplication.model;

import com.project.agriculturalblogapplication.enums.AiAnswerStatus;

import java.time.LocalDateTime;

public final class LaunchMetricRows {

    private LaunchMetricRows() {}

    public record Question(Long questionId, Long askerId, LocalDateTime createdAt) {}

    public record Answer(Long questionId, Long authorId, LocalDateTime createdAt) {}

    public record Activity(Long userId, LocalDateTime createdAt) {}

    public record AiAnswer(Long askerId, LocalDateTime createdAt, AiAnswerStatus status,
                           LocalDateTime reviewedAt, Long reviewerId) {}

    public record Badge(Long expertId, LocalDateTime grantedAt, LocalDateTime revokedAt) {}
}
