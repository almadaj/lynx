package com.schoolar.lynx.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Correção do professor. isCorrect só é aceito em questões abertas; o comentário vale para qualquer resposta.
 */
public record AssignmentReviewRequestDTO(
        @NotNull @Size(max = 100) List<@Valid @NotNull AnswerReview> answers,
        @Size(max = 3000) String generalComment
) {

    public record AnswerReview(
            @NotNull UUID itemId,
            Boolean isCorrect,
            @Size(max = 2000) String comment
    ) {
    }
}
