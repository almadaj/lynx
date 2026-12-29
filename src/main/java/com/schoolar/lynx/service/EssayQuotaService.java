package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayQuotaDTO;
import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Cota mensal de redações por aluno, no mês civil. O uso é a contagem dos pedidos à IA no mês
 * (envios e novas tentativas), menos os que falharam: uma correção que falha não gasta cota.
 * Uma correção ainda em andamento conta, para o aluno não passar do limite enquanto espera.
 */
@Service
public class EssayQuotaService {

    private final EssayCorrectionRepository correctionRepository;
    private final AuthenticatedUserService authUserService;
    private final int monthlyLimit;
    private final Clock clock;

    @Autowired
    public EssayQuotaService(
            EssayCorrectionRepository correctionRepository,
            AuthenticatedUserService authUserService,
            @Value("${essay.quota.monthly-limit:10}") int monthlyLimit
    ) {
        this(correctionRepository, authUserService, monthlyLimit, Clock.systemDefaultZone());
    }

    EssayQuotaService(
            EssayCorrectionRepository correctionRepository,
            AuthenticatedUserService authUserService,
            int monthlyLimit,
            Clock clock
    ) {
        this.correctionRepository = correctionRepository;
        this.authUserService = authUserService;
        this.monthlyLimit = monthlyLimit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EssayQuotaDTO getQuota() {
        LocalDate firstDay = LocalDate.now(clock).withDayOfMonth(1);

        return new EssayQuotaDTO(
                used(authUserService.getId(), firstDay),
                monthlyLimit,
                firstDay.plusMonths(1).atStartOfDay()
        );
    }

    @Transactional(readOnly = true)
    public void requireAvailable(UUID studentId) {
        LocalDate firstDay = LocalDate.now(clock).withDayOfMonth(1);

        if (used(studentId, firstDay) >= monthlyLimit) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Você já usou todas as redações deste mês"
            );
        }
    }

    private long used(UUID studentId, LocalDate firstDay) {
        LocalDateTime from = firstDay.atStartOfDay();
        return correctionRepository.countByStudentIdAndAiStatusNotAndAiRequestedAtGreaterThanEqual(
                studentId,
                EssayAiStatus.FAILED,
                from
        );
    }
}
