package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.EssayScoringMode;
import com.schoolar.lynx.domain.enums.Language;

import java.util.List;

/**
 * Contexto enviado à Lambda de correção. A Lambda monta o prompt; os textos vão em campos
 * separados para que ela os delimite. Não leva dados pessoais do aluno.
 */
public record EssayAiCorrectionRequestDTO(
        Language language,
        Language feedbackLanguage,
        Profile profile,
        BaseText baseText,
        List<Answer> answers
) {

    public record Profile(
            String code,
            int version,
            String label,
            EssayScoringMode scoring,
            double maxScore,
            double scoreStep,
            String examinerRole,
            List<Task> tasks,
            List<Criterion> criteria
    ) {
    }

    public record Task(String code, String label, Integer minWordCount, Integer maxWordCount) {
    }

    public record Criterion(String code, String taskCode, String label, double maxScore, String descriptors) {
    }

    public record BaseText(String title, String content, String instructions) {
    }

    public record Answer(String taskCode, String text, int wordCount) {
    }
}
