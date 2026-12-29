package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.Language;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Texto de base na lista: só título e metadados, sem o texto principal.
 */
public record EssayBaseTextSummaryDTO(
        UUID id,
        String title,
        EssayCategory category,
        Language language,
        EssayRecommendedLevel recommendedLevel,
        int minWordCount,
        int privacy,
        UUID authorId,
        String authorName,
        UUID companyId,
        LocalDateTime createdAt
) {
}
