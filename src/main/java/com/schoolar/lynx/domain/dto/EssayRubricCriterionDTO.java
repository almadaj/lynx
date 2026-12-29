package com.schoolar.lynx.domain.dto;

/**
 * Critério da grade do perfil de certificação. O professor usa como ponto de partida
 * quando a tentativa não tem o resultado da IA (a correção falhou ou ainda não terminou).
 */
public record EssayRubricCriterionDTO(
        String code,
        String label,
        double maxScore
) {
}
