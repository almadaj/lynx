package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.LoginRequestDTO;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.LoginAttemptService;
import com.schoolar.lynx.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private LoginAttemptService loginAttemptService;

    @InjectMocks
    private AuthService authService;

    private LoginRequestDTO loginRequest(String email, String password) {
        LoginRequestDTO dto = new LoginRequestDTO();
        dto.setEmail(email);
        dto.setPassword(password);
        return dto;
    }

    private User user() {
        return User.builder()
                .email("user@lynx.com")
                .password("hashed")
                .build();
    }

    @Test
    void shouldReturn401WhenPasswordIsWrong() {
        when(userRepository.findByEmail("user@lynx.com")).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(loginRequest("user@lynx.com", "wrong"), new MockHttpServletResponse()));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("Credenciais inválidas", ex.getReason());
        verify(loginAttemptService).recordFailure("user@lynx.com");
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void shouldReturnSame401AndStillCheckPasswordWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("ghost@lynx.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");
        when(passwordEncoder.matches("any", "dummy-hash")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(loginRequest("ghost@lynx.com", "any"), new MockHttpServletResponse()));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("Credenciais inválidas", ex.getReason());
        verify(passwordEncoder).matches("any", "dummy-hash");
        verify(loginAttemptService).recordFailure("ghost@lynx.com");
    }

    @Test
    void shouldReturn429WithoutQueryingUserWhenEmailIsBlocked() {
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas"))
                .when(loginAttemptService).checkBlocked("user@lynx.com");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.login(loginRequest("user@lynx.com", "secret"), new MockHttpServletResponse()));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void shouldIssueCredentialsAndResetAttemptsOnSuccess() {
        ReflectionTestUtils.setField(authService, "jwtTokenSecure", true);
        ReflectionTestUtils.setField(authService, "jwtExpirationMs", 900_000L);
        User user = user();
        when(userRepository.findByEmail("user@lynx.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("access");
        when(refreshTokenService.create(user)).thenReturn("refresh");
        MockHttpServletResponse response = new MockHttpServletResponse();

        authService.login(loginRequest("user@lynx.com", "secret"), response);

        verify(loginAttemptService).reset("user@lynx.com");
        verify(loginAttemptService, never()).recordFailure(anyString());
        assertEquals(2, response.getHeaders("Set-Cookie").size());
    }

    @Test
    void accessTokenCookieShouldExpireTogetherWithTheJwt() {
        ReflectionTestUtils.setField(authService, "jwtTokenSecure", true);
        ReflectionTestUtils.setField(authService, "jwtExpirationMs", 900_000L);
        User user = user();
        when(jwtService.generateToken(user)).thenReturn("access");
        when(refreshTokenService.create(user)).thenReturn("refresh");
        MockHttpServletResponse response = new MockHttpServletResponse();

        authService.issueCredentials(user, response);

        String accessCookie = response.getHeaders("Set-Cookie").stream()
                .filter(header -> header.startsWith("access_token="))
                .findFirst()
                .orElseThrow();
        assertTrue(accessCookie.contains("Max-Age=900;"), accessCookie);
    }
}
