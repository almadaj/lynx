package com.schoolar.lynx.domain.event.essay;

import java.util.UUID;

/**
 * Tentativa gravada como PENDING que aguarda a correção da IA.
 */
public record EssayCorrectionRequestedEvent(UUID correctionId) {
}
