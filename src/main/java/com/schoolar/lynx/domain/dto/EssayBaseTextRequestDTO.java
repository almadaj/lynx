package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.Language;
import jakarta.validation.constraints.*;

import java.util.UUID;

/**
 * Cadastro e edição de texto de base. companyId só é usado na criação, para validar o papel
 * do autor na instituição; na edição a instituição não muda.
 */
public record EssayBaseTextRequestDTO(
        UUID companyId,
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 6000) String content,
        @NotBlank @Size(max = 2000) String instructions,
        @NotNull EssayCategory category,
        @NotNull Language language,
        @NotNull EssayRecommendedLevel recommendedLevel,
        @NotNull @Min(0) @Max(1000) Integer minWordCount,
        @NotNull @Min(0) @Max(2) Integer privacy
) {
}
