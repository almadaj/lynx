package com.schoolar.lynx.notification.application.service;

import com.schoolar.lynx.notification.dto.NotificationCountResponse;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.domain.mapper.NotificationMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@AllArgsConstructor
public class NotificationService {
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(30).toMillis();
    private static final long HEARTBEAT_INTERVAL_MS = 25_000;
    static final int MAX_PAGE_SIZE = 50;

    private final NotificationUserRepository notificationUserRepository;
    private final AuthenticatedUserService authenticatedUserService;

    private final Map<UUID, List<SseEmitter>> clients = new ConcurrentHashMap<>();

    public SseEmitter subscribe() {
        UUID userId = authenticatedUserService.getId();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        register(userId, emitter);

        try {
            emitter.send(
                    SseEmitter.event()
                            .name("connected")
                            .data("Conexão SSE estabelecida")
            );
        } catch (IOException e) {
            removeClient(userId, emitter);
            emitter.completeWithError(e);
        }

        return emitter;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> findMyNotifications(Pageable pageable, boolean unreadOnly) {
        UUID userId = authenticatedUserService.getId();
        Pageable boundedPage = PageRequest.of(
                pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), MAX_PAGE_SIZE)
        );
        return notificationUserRepository.findPageByUserId(userId, unreadOnly, boundedPage);
    }

    @Transactional(readOnly = true)
    public NotificationCountResponse countMyNotifications() {
        UUID userId = authenticatedUserService.getId();
        return new NotificationCountResponse(
                notificationUserRepository.countByUserId(userId),
                notificationUserRepository.countByUserIdAndReadAtIsNull(userId)
        );
    }

    @Transactional(readOnly = true)
    public NotificationResponse findNotificationById(UUID notificationId){
        User loggedUser = authenticatedUserService.get();
        UUID userId = loggedUser.getId();
        NotificationUser delivery = notificationUserRepository
                .findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Notificação não encontrada"
                ));

        return NotificationMapper.toDTO(delivery);
    }

    @Transactional
    public void markAsRead(UUID notificationId) {
        User loggedUser = authenticatedUserService.get();
        UUID userId = loggedUser.getId();
        NotificationUser delivery = notificationUserRepository
                .findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Notificação não encontrada"
                ));

        if (delivery.getReadAt() == null) {
            delivery.setReadAt(LocalDateTime.now());
        }
    }

    void register(UUID userId, SseEmitter emitter) {
        clients.computeIfAbsent(
                userId,
                id -> new CopyOnWriteArrayList<>()
        ).add(emitter);

        emitter.onCompletion(() -> removeClient(userId, emitter));
        emitter.onTimeout(() -> removeClient(userId, emitter));
        emitter.onError(error -> removeClient(userId, emitter));
    }

    @Scheduled(fixedRate = HEARTBEAT_INTERVAL_MS)
    public void sendHeartbeat() {
        clients.forEach((userId, userClients) -> {
            for (SseEmitter emitter : userClients) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    // A conexão já foi encerrada pelo container; completar o emitter aqui
                    // (thread fora do container) é proibido pelo Tomcat após o onError.
                    removeClient(userId, emitter);
                }
            }
        });
    }

    private void removeClient(UUID userId, SseEmitter emitter) {
        clients.computeIfPresent(userId, (id, userClients) -> {
            userClients.remove(emitter);
            return userClients.isEmpty() ? null : userClients;
        });
    }

    public void sendToUser(UUID userId, NotificationResponse notification) {
        List<SseEmitter> userClients = clients.get(userId);

        if (userClients == null || userClients.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : userClients) {
            try {
                emitter.send(
                        SseEmitter.event()
                                .name("notification")
                                .data(notification)
                );
            } catch (IOException | IllegalStateException e) {
                removeClient(userId, emitter);
            }
        }
    }
}
