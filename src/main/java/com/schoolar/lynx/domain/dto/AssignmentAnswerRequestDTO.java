package com.schoolar.lynx.domain.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Resposta do aluno: selectedAlternativeId para múltipla escolha, textAnswer para questão aberta.
 */
public record AssignmentAnswerRequestDTO(
        UUID selectedAlternativeId,
        @Size(max = 10000) String textAnswer
) {
}
