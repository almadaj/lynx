package com.schoolar.lynx.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/**
 * Limita a frequência das rotas sensíveis: login, cadastro, classificação e correção por IA.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private enum KeyType { IP, USER }

    private record Policy(String name, String method, String path, KeyType keyType, int limit, Duration window) {
        boolean matches(HttpServletRequest request) {
            return method.equals(request.getMethod()) && path.equals(request.getRequestURI());
        }
    }

    private static final List<Policy> POLICIES = List.of(
            new Policy("login", "POST", "/auth/login", KeyType.IP, 10, Duration.ofMinutes(1)),
            new Policy("register", "POST", "/auth/register", KeyType.IP, 5, Duration.ofHours(1)),
            new Policy("classify", "POST", "/api/question/classify", KeyType.USER, 20, Duration.ofMinutes(1)),
            new Policy("essay-correct", "POST", "/api/essay/correct", KeyType.USER, 3, Duration.ofMinutes(1))
    );

    private static final String TOO_MANY_REQUESTS_BODY =
            "{\"error\":\"Muitas requisições. Tente novamente em instantes.\"}";

    private final RateLimiter rateLimiter;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Policy policy = resolvePolicy(request);
        if (policy == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = policy.name() + ":" + resolveClientKey(request, policy.keyType());
        long retryAfter = rateLimiter.tryAcquire(key, policy.limit(), policy.window());

        if (retryAfter == 0) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(retryAfter));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(TOO_MANY_REQUESTS_BODY);
    }

    private Policy resolvePolicy(HttpServletRequest request) {
        return POLICIES.stream()
                .filter(policy -> policy.matches(request))
                .findFirst()
                .orElse(null);
    }

    private String resolveClientKey(HttpServletRequest request, KeyType keyType) {
        if (keyType == KeyType.USER) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                return "user:" + auth.getName();
            }
        }
        return "ip:" + resolveClientIp(request);
    }

    /**
     * O Railway informa o IP real em X-Real-IP. CF-Connecting-IP só deve ser considerado
     * quando a Cloudflare estiver na frente, pois sem ela o header pode ser falsificado.
     */
    private String resolveClientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
