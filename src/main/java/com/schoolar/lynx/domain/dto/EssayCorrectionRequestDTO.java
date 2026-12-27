package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Language;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Envio da redação. Na primeira versão cada perfil tem uma tarefa, então vai um texto só.
 * companyId é opcional: indica por qual instituição o aluno envia (necessário para pedir
 * correção de professor quando ele tem mais de um vínculo).
 */
public record EssayCorrectionRequestDTO(
        @NotNull UUID baseTextId,
        @NotBlank @Size(max = 50) String profileCode,
        @NotBlank @Size(min = 200, max = 4000) String text,
        Language feedbackLanguage,
        boolean requestTeacherReview,
        UUID companyId
) {
}
