package com.schoolar.lynx.domain.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * isCorrect nulo: resposta ainda não corrigida.
 */
public record AssignmentAnswerDTO(
        UUID id,
        UUID selectedAlternativeId,
        String textAnswer,
        Boolean isCorrect,
        String teacherComment,
        LocalDateTime answeredAt,
        LocalDateTime reviewedAt
) {
}
