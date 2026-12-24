package com.schoolar.lynx.notification.application.service;

import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    void heartbeatShouldNotQueryDatabase() {
        notificationService.register(UUID.randomUUID(), new CountingEmitter(false));

        notificationService.sendHeartbeat();

        verifyNoInteractions(notificationUserRepository, authenticatedUserService);
    }

    private static class CountingEmitter extends SseEmitter {
        private final boolean failOnSend;
        private int sendAttempts;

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
    }
}
