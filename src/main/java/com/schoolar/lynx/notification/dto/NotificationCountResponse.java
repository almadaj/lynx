package com.schoolar.lynx.notification.dto;

public record NotificationCountResponse(
        long total,
        long unread
) {}
