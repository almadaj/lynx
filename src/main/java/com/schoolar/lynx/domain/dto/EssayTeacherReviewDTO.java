package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.model.EssayCriterionResult;
import com.schoolar.lynx.domain.model.EssayTeacherComment;

import java.time.LocalDateTime;
import java.util.List;

public record EssayTeacherReviewDTO(
        String reviewerName,
        double score,
        List<EssayCriterionResult> criteria,
        List<EssayTeacherComment> comments,
        String generalComment,
        LocalDateTime reviewedAt
) {
}
