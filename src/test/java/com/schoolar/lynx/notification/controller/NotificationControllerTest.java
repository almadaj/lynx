package com.schoolar.lynx.notification.controller;

import com.schoolar.lynx.domain.enums.EventType;
import com.schoolar.lynx.notification.application.service.NotificationService;
import com.schoolar.lynx.notification.dto.NotificationCountResponse;
import com.schoolar.lynx.notification.dto.NotificationResponse;
import com.schoolar.lynx.security.RateLimiter;
import com.schoolar.lynx.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Protege o formato JSON consumido pelo front (lynx_front: Page&lt;T&gt; e NotificationCountResponse).
 */
@WebMvcTest(NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private RateLimiter rateLimiter;

    @Test
    void shouldReturnPageWithFieldsUsedByTheFront() throws Exception {
        NotificationResponse notification = new NotificationResponse(
                UUID.randomUUID(), "Nova turma criada", "A turma X foi criada.",
                EventType.CLASS_CREATED, LocalDateTime.now(), null, null
        );
        when(notificationService.findMyNotifications(any(Pageable.class), eq(false)))
                .thenReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 41));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(notification.getId().toString()))
                .andExpect(jsonPath("$.content[0].title").value("Nova turma criada"))
                .andExpect(jsonPath("$.totalElements").value(41))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.empty").value(false))
                .andExpect(jsonPath("$.pageable").doesNotExist());
    }

    @Test
    void shouldUseDefaultPageSizeAndForwardUnreadFilter() throws Exception {
        when(notificationService.findMyNotifications(any(Pageable.class), eq(true)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/notifications").param("unread", "true").param("page", "1"))
                .andExpect(status().isOk());

        verify(notificationService).findMyNotifications(PageRequest.of(1, 20), true);
    }

    @Test
    void shouldReturnCounts() throws Exception {
        when(notificationService.countMyNotifications()).thenReturn(new NotificationCountResponse(12, 4));

        mockMvc.perform(get("/api/notifications/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(12))
                .andExpect(jsonPath("$.unread").value(4));
    }
}
