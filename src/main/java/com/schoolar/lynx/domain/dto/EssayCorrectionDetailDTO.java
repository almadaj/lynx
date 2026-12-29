package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.EssayCriterionResult;
import com.schoolar.lynx.domain.model.EssayErrorResult;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Correção completa: resultado da IA e, se houver, a revisão do professor.
 * Os campos da IA (aiScore, criteria, errors...) são nulos enquanto aiStatus não é COMPLETED;
 * score também, até a IA ou o professor darem uma nota.
 */
public record EssayCorrectionDetailDTO(
        UUID id,
        UUID baseTextId,
        String baseTextTitle,
        UUID studentId,
        String studentName,
        String className,
        Language language,
        Language feedbackLanguage,
        int attemptNumber,
        int wordCount,
        Double aiScore,
        Double score,
        double maxScore,
        boolean eliminatory,
        String profileCode,
        int profileVersion,
        LanguageLevel targetLevel,
        LanguageLevel achievedLevel,
        LocalDateTime correctedAt,
        EssayAiStatus aiStatus,
        LocalDateTime createdAt,
        boolean requestTeacherReview,
        EssayReviewStatus reviewStatus,
        LocalDateTime reviewRequestedAt,
        String instructions,
        int minWordCount,
        String text,
        List<EssayCriterionResult> criteria,
        List<EssayErrorResult> errors,
        List<String> revisionSuggestions,
        String generalFeedback,
        EssayTeacherReviewDTO teacherReview,
        // Grade do perfil; só vem preenchida na tela de quem pode revisar
        List<EssayRubricCriterionDTO> rubric
) {
}
