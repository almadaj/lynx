package com.schoolar.lynx.domain.enums;

/**
 * Situação da correção da IA de uma tentativa. FAILED não conta na cota.
 */
public enum EssayAiStatus {
    PENDING,
    COMPLETED,
    FAILED
}
