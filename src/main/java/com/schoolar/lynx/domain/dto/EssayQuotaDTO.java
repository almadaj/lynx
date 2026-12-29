package com.schoolar.lynx.domain.dto;

import java.time.LocalDateTime;

public record EssayQuotaDTO(
        long used,
        int limit,
        LocalDateTime resetsAt
) {
}
