package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.model.EssayTeacherComment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Revisão do professor. A nota final é a soma dos critérios, calculada no backend.
 */
public record EssayTeacherReviewRequestDTO(
        @NotEmpty @Size(max = 50) List<@Valid @NotNull CriterionReview> criteria,
        @Size(max = 3000) String generalComment,
        @Size(max = 200) List<@NotNull EssayTeacherComment> comments
) {

    public record CriterionReview(
            @NotBlank @Size(max = 50) String code,
            @NotNull Double score,
            @Size(max = 1000) String comment
    ) {
    }
}
