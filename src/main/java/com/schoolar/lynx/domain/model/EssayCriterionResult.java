package com.schoolar.lynx.domain.model;

/**
 * Nota de um critério do perfil, gravada em JSON na correção.
 */
public record EssayCriterionResult(
        String code,
        String taskCode,
        String label,
        double score,
        double maxScore,
        String comment
) {
}
