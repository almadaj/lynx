package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;

public record CertificationProfileSummaryDTO(
        String code,
        String label,
        Language language,
        LanguageLevel targetLevel,
        double maxScore
) {
}
