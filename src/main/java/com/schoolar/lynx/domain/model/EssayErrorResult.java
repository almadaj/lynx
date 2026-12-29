package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.EssayErrorCategory;
import com.schoolar.lynx.domain.enums.EssayErrorSeverity;

/**
 * Erro apontado pela IA. startIndex e endIndex são calculados pelo backend no texto da
 * tarefa; -1 quando o trecho não foi encontrado.
 */
public record EssayErrorResult(
        String taskCode,
        EssayErrorCategory category,
        EssayErrorSeverity severity,
        String excerpt,
        int startIndex,
        int endIndex,
        String suggestion,
        String explanation
) {
}
