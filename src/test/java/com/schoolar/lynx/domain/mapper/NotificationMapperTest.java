package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.domain.model.Notification;
import com.schoolar.lynx.domain.model.NotificationUser;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationMapperTest {

    @Test
    void shouldUseDeliveryIdSoTheClientCanMarkItAsRead() {
        Notification notification = Notification.builder()
                .id(UUID.randomUUID())
                .title("Nova turma criada")
                .message("A turma X foi criada.")
                .type(EventType.CLASS_CREATED)
                .createdAt(LocalDateTime.now())
                .build();
        NotificationUser delivery = NotificationUser.builder()
                .id(UUID.randomUUID())
                .notification(notification)
                .build();

        NotificationResponse response = NotificationMapper.toDTO(delivery);

        assertEquals(delivery.getId(), response.getId());
        assertEquals(notification.getTitle(), response.getTitle());
    }
}
