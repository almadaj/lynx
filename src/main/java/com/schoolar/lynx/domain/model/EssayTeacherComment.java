package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.EssayErrorCategory;

/**
 * Marcação do professor num trecho da redação. As posições vêm da seleção no front.
 */
public record EssayTeacherComment(
        String excerpt,
        int startIndex,
        int endIndex,
        EssayErrorCategory category,
        String suggestion,
        String comment
) {
}
