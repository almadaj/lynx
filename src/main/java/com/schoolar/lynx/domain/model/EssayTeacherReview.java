package com.schoolar.lynx.domain.model;

import java.util.List;

/**
 * Revisão do professor, gravada em JSON. Quem revisou e quando ficam em colunas próprias.
 */
public record EssayTeacherReview(
        List<EssayCriterionResult> criteria,
        List<EssayTeacherComment> comments,
        String generalComment
) {
}
