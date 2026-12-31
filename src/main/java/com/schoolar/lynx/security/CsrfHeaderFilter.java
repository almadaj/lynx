package com.schoolar.lynx.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Proteção contra CSRF para a autenticação por cookie com SameSite=None.
 *
 * Exige um header customizado nas requisições que alteram dados. Um site de terceiros
 * só consegue enviar esse header numa requisição cross-origin após o preflight do CORS,
 * que é recusado para origens fora da lista liberada em {@code SecurityConfig}.
 */
@Component
public class CsrfHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Requested-With";
    public static final String HEADER_VALUE = "XMLHttpRequest";

    private static final Set<String> STATE_CHANGING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final String FORBIDDEN_BODY = "{\"error\":\"Requisição não permitida.\"}";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !STATE_CHANGING_METHODS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!HEADER_VALUE.equals(request.getHeader(HEADER_NAME))) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(FORBIDDEN_BODY);
            return;
        }

        filterChain.doFilter(request, response);
    }
}
