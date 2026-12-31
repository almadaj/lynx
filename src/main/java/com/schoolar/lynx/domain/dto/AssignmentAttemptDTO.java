package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Tentativa com as questões e respostas. Para o aluno, o gabarito segue a regra do modo de correção.
 */
public record AssignmentAttemptDTO(
        UUID id,
        UUID assignmentId,
        String assignmentTitle,
        AssignmentCorrectionMode correctionMode,
        LocalDateTime availableUntil,
        UUID studentId,
        String studentName,
        AssignmentAttemptStatus status,
        LocalDateTime startedAt,
        LocalDateTime submittedAt,
        int correctCount,
        int totalCount,
        Double score,
        Double maxScore,
        String generalComment,
        LocalDateTime reviewedAt,
        List<AssignmentItemDTO> items
) {
}
