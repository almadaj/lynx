package com.schoolar.lynx.notification.application.service;

import com.schoolar.lynx.notification.repository.NotificationUserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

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
}
