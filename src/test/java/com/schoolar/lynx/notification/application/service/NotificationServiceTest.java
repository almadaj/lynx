package com.schoolar.lynx.notification.application.service;

import com.schoolar.lynx.notification.dto.NotificationCountResponse;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationUserRepository notificationUserRepository;
    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void subscribeShouldNotQueryDatabase() {
        when(authenticatedUserService.getId()).thenReturn(UUID.randomUUID());

        notificationService.subscribe();

        verify(authenticatedUserService).getId();
        verify(authenticatedUserService, never()).get();
        verifyNoInteractions(notificationUserRepository);
    }

    @Test
    void subscribeShouldUseFiniteTimeout() {
        when(authenticatedUserService.getId()).thenReturn(UUID.randomUUID());

        SseEmitter emitter = notificationService.subscribe();

        assertNotNull(emitter.getTimeout());
        assertTrue(emitter.getTimeout() > 0);
    }

    @Test
    void heartbeatShouldPingEveryConnectedEmitter() {
        UUID userId = UUID.randomUUID();
        CountingEmitter first = new CountingEmitter(false);
        CountingEmitter second = new CountingEmitter(false);
        notificationService.register(userId, first);
        notificationService.register(UUID.randomUUID(), second);

        notificationService.sendHeartbeat();

        assertEquals(1, first.sendAttempts);
        assertEquals(1, second.sendAttempts);
    }

    @Test
    void heartbeatShouldRemoveEmitterWhenSendFails() {
        UUID userId = UUID.randomUUID();
        CountingEmitter dead = new CountingEmitter(true);
        CountingEmitter alive = new CountingEmitter(false);
        notificationService.register(userId, dead);
        notificationService.register(userId, alive);

        notificationService.sendHeartbeat();
        notificationService.sendHeartbeat();

        assertEquals(1, dead.sendAttempts);
        assertEquals(2, alive.sendAttempts);
    }

    @Test
    void heartbeatShouldNotCompleteEmitterWhenSendFails() {
        UUID userId = UUID.randomUUID();
        CountingEmitter dead = new CountingEmitter(true);
        notificationService.register(userId, dead);

        assertDoesNotThrow(() -> notificationService.sendHeartbeat());

        assertEquals(0, dead.completeWithErrorAttempts);
    }

    @Test
    void heartbeatShouldNotQueryDatabase() {
        notificationService.register(UUID.randomUUID(), new CountingEmitter(false));

        notificationService.sendHeartbeat();

        verifyNoInteractions(notificationUserRepository, authenticatedUserService);
    }

    @Test
    void findMyNotificationsShouldUseAuthenticatedUserAndForwardFilter() {
        UUID userId = UUID.randomUUID();
        when(authenticatedUserService.getId()).thenReturn(userId);
        Page<NotificationResponse> expected = new PageImpl<>(List.of(new NotificationResponse()));
        when(notificationUserRepository.findPageByUserId(eq(userId), eq(true), any(Pageable.class)))
                .thenReturn(expected);

        Page<NotificationResponse> result = notificationService.findMyNotifications(PageRequest.of(2, 20), true);

        assertSame(expected, result);
        verify(notificationUserRepository).findPageByUserId(userId, true, PageRequest.of(2, 20));
        verify(authenticatedUserService, never()).get();
    }

    @Test
    void findMyNotificationsShouldCapPageSize() {
        UUID userId = UUID.randomUUID();
        when(authenticatedUserService.getId()).thenReturn(userId);
        when(notificationUserRepository.findPageByUserId(any(), anyBoolean(), any())).thenReturn(Page.empty());

        notificationService.findMyNotifications(PageRequest.of(0, 10_000), false);

        verify(notificationUserRepository).findPageByUserId(
                userId, false, PageRequest.of(0, NotificationService.MAX_PAGE_SIZE)
        );
    }

    @Test
    void findMyNotificationsShouldIgnoreClientSort() {
        UUID userId = UUID.randomUUID();
        when(authenticatedUserService.getId()).thenReturn(userId);
        when(notificationUserRepository.findPageByUserId(any(), anyBoolean(), any())).thenReturn(Page.empty());

        notificationService.findMyNotifications(PageRequest.of(0, 20, Sort.by("user.password")), false);

        verify(notificationUserRepository).findPageByUserId(userId, false, PageRequest.of(0, 20));
    }

    @Test
    void countMyNotificationsShouldReturnTotalAndUnread() {
        UUID userId = UUID.randomUUID();
        when(authenticatedUserService.getId()).thenReturn(userId);
        when(notificationUserRepository.countByUserId(userId)).thenReturn(12L);
        when(notificationUserRepository.countByUserIdAndReadAtIsNull(userId)).thenReturn(4L);

        NotificationCountResponse counts = notificationService.countMyNotifications();

        assertEquals(12L, counts.total());
        assertEquals(4L, counts.unread());
    }

    private static class CountingEmitter extends SseEmitter {
        private final boolean failOnSend;
        private int sendAttempts;
        private int completeWithErrorAttempts;

        CountingEmitter(boolean failOnSend) {
            this.failOnSend = failOnSend;
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            sendAttempts++;
            if (failOnSend) {
                throw new IOException("Broken pipe");
            }
        }

        @Override
        public void completeWithError(Throwable ex) {
            completeWithErrorAttempts++;
            // Simula o Tomcat após o onError: completar fora do container é proibido
            throw new IllegalStateException("AsyncContext already in error state");
        }
    }
}
