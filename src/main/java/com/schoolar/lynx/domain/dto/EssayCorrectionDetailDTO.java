package com.schoolar.lynx.domain.dto;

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
        double aiScore,
        double score,
        double maxScore,
        boolean eliminatory,
        String profileCode,
        int profileVersion,
        LanguageLevel targetLevel,
        LanguageLevel achievedLevel,
        LocalDateTime correctedAt,
        EssayReviewStatus reviewStatus,
        LocalDateTime reviewRequestedAt,
        String instructions,
        int minWordCount,
        String text,
        List<EssayCriterionResult> criteria,
        List<EssayErrorResult> errors,
        List<String> revisionSuggestions,
        String generalFeedback,
        EssayTeacherReviewDTO teacherReview
) {
}
