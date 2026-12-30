package com.schoolar.lynx.domain.dto;

import java.util.UUID;

/**
 * isCorrect nulo: gabarito oculto.
 */
public record AssignmentAlternativeDTO(
        UUID id,
        int altOrder,
        String alternativeText,
        Boolean isCorrect
) {
}
