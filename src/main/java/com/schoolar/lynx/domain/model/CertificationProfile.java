package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.EssayScoringMode;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;

import java.util.List;

/**
 * Perfil de certificação (grade de correção), carregado de resources/essay/profiles.
 * Não tem tabela: cada correção grava code e version do perfil usado.
 */
public record CertificationProfile(
        String code,
        int version,
        boolean active,
        String family,
        String label,
        Language language,
        LanguageLevel targetLevel,
        EssayScoringMode scoring,
        double maxScore,
        double scoreStep,
        Double eliminatoryBelow,
        List<LevelBand> levelBands,
        String examinerRole,
        List<Task> tasks,
        List<Criterion> criteria
) {

    public record LevelBand(LanguageLevel level, double minScore) {
    }

    public record Task(String code, String label, Integer minWordCount, Integer maxWordCount) {
    }

    /**
     * taskCode nulo: o critério vale para a prova inteira.
     */
    public record Criterion(String code, String taskCode, String label, double maxScore, String descriptors) {
    }
}
