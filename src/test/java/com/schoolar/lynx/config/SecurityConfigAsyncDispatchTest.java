package com.schoolar.lynx.config;

import com.schoolar.lynx.notification.application.service.NotificationService;
import com.schoolar.lynx.notification.controller.NotificationController;
import com.schoolar.lynx.security.CsrfHeaderFilter;
import com.schoolar.lynx.security.JwtFilter;
import com.schoolar.lynx.security.RateLimitFilter;
import com.schoolar.lynx.security.RateLimiter;
import com.schoolar.lynx.service.JwtService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O fim de uma conexão SSE (timeout, desconexão do cliente) gera um dispatch ASYNC ou ERROR que
 * passa de novo pela cadeia do Spring Security. O JwtFilter não roda nesse dispatch, então ele não
 * pode ser barrado pela autorização: a requisição original já foi autorizada.
 */
@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, JwtFilter.class, RateLimitFilter.class, CsrfHeaderFilter.class})
@ActiveProfiles("test")
class SecurityConfigAsyncDispatchTest {

    private static final String TOKEN = "valid-token";
    private static final String EMAIL = "aluno@lynx.com";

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
    void shouldNotDenyAsyncDispatchWhenSseStreamCompletes() throws Exception {
        UserDetails userDetails = User.withUsername(EMAIL).password("x").roles("STUDENT").build();
        when(jwtService.extractUsername(TOKEN)).thenReturn(EMAIL);
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(userDetails);
        when(jwtService.isTokenValid(anyString(), any(UserDetails.class))).thenReturn(true);

        SseEmitter emitter = new SseEmitter();
        when(notificationService.subscribe()).thenReturn(emitter);

        MvcResult result = mockMvc.perform(get("/api/notifications/stream")
                        .cookie(new Cookie("access_token", TOKEN)))
                .andExpect(request().asyncStarted())
                .andReturn();

        emitter.complete();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk());
    }

    @Test
    void shouldNotDenyErrorDispatchWhenSseClientDisconnects() throws Exception {
        // Quando o cliente cai, o Tomcat faz um dispatch ERROR para /error sem passar pelo JwtFilter
        int status = mockMvc.perform(get("/api/notifications/stream")
                        .with(request -> {
                            request.setDispatcherType(DispatcherType.ERROR);
                            return request;
                        }))
                .andReturn()
                .getResponse()
                .getStatus();

        assertNotEquals(401, status);
        assertNotEquals(403, status);
    }

    @Test
    void shouldStillRejectStreamRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/notifications/stream"))
                .andExpect(status().isUnauthorized());
    }
}
