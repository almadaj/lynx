package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Criação e edição de lista. courseClassId é ignorado na edição: a lista não muda de turma.
 * questionIds define a ordem das questões na lista. availableUntil nulo: sem prazo, encerra com a turma.
 */
public record QuestionAssignmentRequestDTO(
        UUID courseClassId,
        @NotBlank @Size(max = 150) String title,
        @Size(max = 3000) String description,
        @NotNull LocalDateTime availableFrom,
        LocalDateTime availableUntil,
        @NotNull AssignmentCorrectionMode correctionMode,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 3, fraction = 2) BigDecimal maxScore,
        @NotEmpty @Size(max = 100) List<@NotNull UUID> questionIds
) {
}
