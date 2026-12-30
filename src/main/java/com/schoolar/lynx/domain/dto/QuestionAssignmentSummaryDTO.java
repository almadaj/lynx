package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentAvailability;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Linha da listagem de listas da turma. Os campos de tentativa só vêm para o aluno (nulos se ainda não iniciou).
 */
public record QuestionAssignmentSummaryDTO(
        UUID id,
        UUID courseClassId,
        String title,
        String description,
        LocalDateTime availableFrom,
        LocalDateTime availableUntil,
        AssignmentAvailability availability,
        AssignmentCorrectionMode correctionMode,
        Double maxScore,
        int itemCount,
        UUID attemptId,
        AssignmentAttemptStatus attemptStatus,
        Integer correctCount,
        Double score
) {
}
