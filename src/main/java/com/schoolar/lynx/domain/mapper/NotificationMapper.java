package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;


public class NotificationMapper {
    public static NotificationResponse toDTO(NotificationUser delivery) {
        if (delivery == null) return null;

        Notification notification = delivery.getNotification();

        return new NotificationResponse(
                delivery.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.getCreatedAt(),
                delivery.getReadAt(),
                notification.getReferenceId()
        );
    }
}
