package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AssignmentAvailability;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Visão do professor: a lista com o gabarito.
 */
public record QuestionAssignmentDetailDTO(
        UUID id,
        UUID courseClassId,
        String courseClassName,
        UUID authorId,
        String authorName,
        String title,
        String description,
        LocalDateTime availableFrom,
        LocalDateTime availableUntil,
        AssignmentAvailability availability,
        AssignmentCorrectionMode correctionMode,
        Double maxScore,
        LocalDateTime createdAt,
        List<AssignmentItemDTO> items
) {
}
