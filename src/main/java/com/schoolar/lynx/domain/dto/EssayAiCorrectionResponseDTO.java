package com.schoolar.lynx.domain.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Resposta da Lambda de correção. Não é confiável: passa pelo EssayAiResponseValidator.
 * Enums chegam como texto para que um valor inválido descarte só o item, não a resposta.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EssayAiCorrectionResponseDTO(
        List<Error> errors,
        List<CriterionScore> criteria,
        Double globalScore,
        List<String> revisionSuggestions,
        String generalFeedback
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Error(
            String taskCode,
            String category,
            String severity,
            String excerpt,
            String suggestion,
            String explanation
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CriterionScore(String code, Double score, String comment) {
    }
}
