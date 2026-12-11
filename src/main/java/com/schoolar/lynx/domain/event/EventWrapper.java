package com.schoolar.lynx.domain.event;

public record EventWrapper(
        String eventType,
        String payload
) {}