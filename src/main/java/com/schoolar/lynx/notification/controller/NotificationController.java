package com.schoolar.lynx.notification.controller;

import com.schoolar.lynx.domain.dto.PageResponseDTO;
import com.schoolar.lynx.notification.dto.NotificationCountResponse;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping(
            value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter stream() {
        return notificationService.subscribe();
    }

    @GetMapping
    public ResponseEntity<PageResponseDTO<NotificationResponse>> getMyNotifications(
            @PageableDefault(size = 20) Pageable pageable,
            @RequestParam(defaultValue = "false") boolean unread
    ) {
        return ResponseEntity.ok(PageResponseDTO.from(notificationService.findMyNotifications(pageable, unread)));
    }

    @GetMapping("/counts")
    public ResponseEntity<NotificationCountResponse> getMyNotificationCounts() {
        return ResponseEntity.ok(notificationService.countMyNotifications());
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponse> getNotificationById(@PathVariable UUID id){
        return ResponseEntity.ok(notificationService.findNotificationById(id));
    }

    @PostMapping("/{id}/read")
    public void setReadNotification(@PathVariable UUID id){
        notificationService.markAsRead(id);
    }
}
