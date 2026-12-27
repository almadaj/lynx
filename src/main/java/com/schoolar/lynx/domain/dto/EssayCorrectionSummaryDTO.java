package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Linha da fila de correções do professor e da coordenação, sem o texto da redação.
 */
public record EssayCorrectionSummaryDTO(
        UUID id,
        UUID baseTextId,
        String baseTextTitle,
        UUID studentId,
        String studentName,
        String className,
        Language language,
        int attemptNumber,
        int wordCount,
        double aiScore,
        double score,
        double maxScore,
        LocalDateTime correctedAt,
        EssayReviewStatus reviewStatus,
        LocalDateTime reviewRequestedAt
) {
}
