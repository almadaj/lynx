package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayQuotaDTO;
import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EssayQuotaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime MONTH_START = LocalDateTime.of(2026, 12, 1, 0, 0);

    private EssayCorrectionRepository correctionRepository;
    private AuthenticatedUserService authUserService;
    private EssayQuotaService service;
    private final UUID studentId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        correctionRepository = mock(EssayCorrectionRepository.class);
        authUserService = mock(AuthenticatedUserService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-27T15:00:00Z"), ZONE);
        service = new EssayQuotaService(correctionRepository, authUserService, 10, clock);
    }

    @Test
    void getQuota_shouldCountCorrectionsOfCurrentMonth() {
        when(authUserService.getId()).thenReturn(studentId);
        when(correctionRepository.countByStudentIdAndAiStatusNotAndAiRequestedAtGreaterThanEqual(studentId, EssayAiStatus.FAILED, MONTH_START)).thenReturn(3L);

        EssayQuotaDTO quota = service.getQuota();

        assertEquals(3, quota.used());
        assertEquals(10, quota.limit());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), quota.resetsAt());
    }

    @Test
    void requireAvailable_shouldReturn429WhenLimitIsReached() {
        when(correctionRepository.countByStudentIdAndAiStatusNotAndAiRequestedAtGreaterThanEqual(studentId, EssayAiStatus.FAILED, MONTH_START)).thenReturn(10L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.requireAvailable(studentId));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }

    @Test
    void requireAvailable_shouldPassBelowLimit() {
        when(correctionRepository.countByStudentIdAndAiStatusNotAndAiRequestedAtGreaterThanEqual(studentId, EssayAiStatus.FAILED, MONTH_START)).thenReturn(9L);

        assertDoesNotThrow(() -> service.requireAvailable(studentId));
    }
}
