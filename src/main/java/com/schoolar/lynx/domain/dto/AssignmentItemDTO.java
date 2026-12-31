package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.QuestionType;

import java.util.List;
import java.util.UUID;

/**
 * Questão da lista. expectedAnswer e o isCorrect das alternativas ficam nulos enquanto o gabarito não pode ser mostrado.
 * answer só vem na visão de uma tentativa. sourceQuestionId só vem para o professor.
 */
public record AssignmentItemDTO(
        UUID id,
        UUID sourceQuestionId,
        int itemOrder,
        QuestionType questionType,
        String header,
        String body,
        String footer,
        String expectedAnswer,
        List<AssignmentAlternativeDTO> alternatives,
        AssignmentAnswerDTO answer
) {
}
