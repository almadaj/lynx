package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Linha por aluno da turma na visão do professor. attemptId e status nulos: o aluno ainda não iniciou.
 * pendingReviewCount: questões abertas enviadas aguardando correção.
 */
public record AssignmentAttemptSummaryDTO(
        UUID attemptId,
        UUID studentId,
        String studentName,
        AssignmentAttemptStatus status,
        LocalDateTime submittedAt,
        Integer correctCount,
        Integer totalCount,
        Double score,
        int pendingReviewCount
) {
}
