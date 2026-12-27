package com.schoolar.lynx.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter(new RateLimiter());

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse call(String method, String uri, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.addHeader("X-Real-IP", ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void shouldNotLimitRoutesWithoutPolicy() throws Exception {
        for (int i = 0; i < 50; i++) {
            assertEquals(200, call("GET", "/api/question", "1.1.1.1").getStatus());
        }
    }

    @Test
    void shouldReturn429WhenLoginLimitIsExceeded() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertEquals(200, call("POST", "/auth/login", "2.2.2.2").getStatus());
        }

        MockHttpServletResponse response = call("POST", "/auth/login", "2.2.2.2");

        assertEquals(429, response.getStatus());
        assertNotNull(response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("\"error\""));
    }

    @Test
    void shouldLimitLoginPerIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            call("POST", "/auth/login", "3.3.3.3");
        }

        assertEquals(429, call("POST", "/auth/login", "3.3.3.3").getStatus());
        assertEquals(200, call("POST", "/auth/login", "4.4.4.4").getStatus());
    }

    @Test
    void shouldLimitRegister() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertEquals(200, call("POST", "/auth/register", "5.5.5.5").getStatus());
        }

        assertEquals(429, call("POST", "/auth/register", "5.5.5.5").getStatus());
    }

    @Test
    void shouldLimitClassifyPerAuthenticatedUserRegardlessOfIp() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("teacher@lynx.com", null, List.of()));

        for (int i = 0; i < 20; i++) {
            assertEquals(200, call("POST", "/api/question/classify", "10.0.0." + i).getStatus());
        }

        assertEquals(429, call("POST", "/api/question/classify", "10.0.0.99").getStatus());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("other@lynx.com", null, List.of()));
        assertEquals(200, call("POST", "/api/question/classify", "10.0.0.99").getStatus());
    }

    @Test
    void shouldLimitEssayCorrectionPerAuthenticatedUser() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("student@lynx.com", null, List.of()));

        for (int i = 0; i < 3; i++) {
            assertEquals(200, call("POST", "/api/essay/correct", "10.0.1." + i).getStatus());
        }

        assertEquals(429, call("POST", "/api/essay/correct", "10.0.1.99").getStatus());
        // Outras rotas de redação não entram no limite da correção
        assertEquals(200, call("GET", "/api/essay/quota", "10.0.1.99").getStatus());
    }
}
