package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.mapper.EssayMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.messaging.EssayCorrectionProducer;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.utils.EssayTextSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class EssayCorrectionService {

    static final int MIN_TEXT_LENGTH = 200;
    static final int MAX_TEXT_LENGTH = 8000;

    private final EssayCorrectionRepository correctionRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final EssayBaseTextService baseTextService;
    private final CertificationProfileRegistry profileRegistry;
    private final EssayQuotaService quotaService;
    private final EssayCorrectionProducer correctionProducer;
    private final AuthenticatedUserService authUserService;
    private final TransactionTemplate transactionTemplate;

    public List<CertificationProfileSummaryDTO> findProfiles() {
        return profileRegistry.findAllActive()
                .stream()
                .map(EssayMapper::toProfileSummaryDTO)
                .toList();
    }

    /**
     * Grava a tentativa como PENDING e entrega a correção à fila: o aluno não espera a IA.
     * Sem transação de propósito: a mensagem só pode sair depois do commit, senão o consumer
     * poderia ler a tentativa antes de ela existir.
     */
    public EssayCorrectionDetailDTO correct(EssayCorrectionRequestDTO dto) {
        User student = authUserService.get();
        EssayBaseText baseText = baseTextService.getVisible(dto.baseTextId(), student.getId());
        CertificationProfile profile = resolveProfile(dto.profileCode(), baseText);

        quotaService.requireAvailable(student.getId());
        Company company = resolveCompany(student.getId(), dto.companyId(), dto.requestTeacherReview());

        String text = EssayTextSanitizer.sanitize(dto.text());
        if (text.length() < MIN_TEXT_LENGTH || text.length() > MAX_TEXT_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A redação deve ter entre " + MIN_TEXT_LENGTH + " e " + MAX_TEXT_LENGTH + " caracteres"
            );
        }

        int wordCount = EssayTextSanitizer.countWords(text);
        if (wordCount < baseText.getMinWordCount()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A redação precisa ter pelo menos " + baseText.getMinWordCount() + " palavras"
            );
        }

        Language feedbackLanguage = dto.feedbackLanguage() != null ? dto.feedbackLanguage() : baseText.getLanguage();

        EssayCorrection saved = saveAttempt(() -> EssayCorrection.builder()
                .student(student)
                .baseText(baseText)
                .company(company)
                .profileCode(profile.code())
                .profileVersion(profile.version())
                .language(baseText.getLanguage())
                .feedbackLanguage(feedbackLanguage)
                .targetLevel(profile.targetLevel())
                .text(text)
                .wordCount(wordCount)
                .maxScore(BigDecimal.valueOf(profile.maxScore()))
                .aiStatus(EssayAiStatus.PENDING)
                .aiRequestedAt(LocalDateTime.now())
                .requestTeacherReview(dto.requestTeacherReview())
                .reviewStatus(EssayReviewStatus.NOT_REQUESTED)
                .build());

        return EssayMapper.toDetailDTO(requestAi(saved), null);
    }

    /**
     * Pede a correção da IA de novo para uma tentativa que falhou. Gasta cota, e só vale
     * enquanto o professor não corrigiu a redação.
     */
    public EssayCorrectionDetailDTO retryAi(UUID id) {
        UUID studentId = authUserService.getId();

        EssayCorrection correction = transactionTemplate.execute(status -> {
            EssayCorrection current = correctionRepository.findDetailedById(id)
                    .filter(found -> found.getStudent().getId().equals(studentId))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Correção não encontrada"));

            if (current.getAiStatus() != EssayAiStatus.FAILED
                    || current.getReviewStatus() == EssayReviewStatus.REVIEWED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Esta redação não pode ser enviada para a IA de novo"
                );
            }

            quotaService.requireAvailable(studentId);
            current.setAiStatus(EssayAiStatus.PENDING);
            current.setAiRequestedAt(LocalDateTime.now());
            return current;
        });

        return EssayMapper.toDetailDTO(requestAi(correction), null);
    }

    /**
     * Histórico do próprio aluno. Não exige que o texto de base ainda seja visível:
     * as tentativas continuam dele mesmo se o texto for excluído ou ficar privado.
     */
    @Transactional(readOnly = true)
    public List<EssayCorrectionDetailDTO> findAttempts(UUID baseTextId) {
        return correctionRepository
                .findAllByStudentIdAndBaseTextIdOrderByAttemptNumberAsc(authUserService.getId(), baseTextId)
                .stream()
                .map(correction -> EssayMapper.toDetailDTO(correction, null))
                .toList();
    }

    private CertificationProfile resolveProfile(String profileCode, EssayBaseText baseText) {
        CertificationProfile profile = profileRegistry.findActive(profileCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Perfil de certificação não encontrado"
                ));

        if (profile.language() != baseText.getLanguage()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O perfil de certificação não corresponde ao idioma do texto de base"
            );
        }

        if (profile.tasks().size() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Perfis com mais de uma tarefa ainda não são suportados"
            );
        }

        return profile;
    }

    /**
     * Instituição pela qual o aluno envia. O companyId do cliente só é aceito se o aluno tiver
     * vínculo ativo nele; sem companyId, usa o único vínculo ativo, se houver.
     */
    private Company resolveCompany(UUID studentId, UUID companyId, boolean requestTeacherReview) {
        List<UserCompany> memberships = userCompanyRepository.findAllByUserIdAndActiveTrue(studentId);

        Company company;
        if (companyId != null) {
            company = memberships.stream()
                    .map(UserCompany::getCompany)
                    .filter(found -> found.getId().equals(companyId))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Usuário não pertence à empresa."
                    ));
        } else {
            company = memberships.size() == 1 ? memberships.getFirst().getCompany() : null;
        }

        if (requestTeacherReview && company == null) {
            throw new ResponseStatusException(
                    memberships.isEmpty() ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST,
                    memberships.isEmpty()
                            ? "A correção por professor exige vínculo com uma instituição"
                            : "Informe a instituição para pedir a correção de um professor"
            );
        }

        return company;
    }

    /**
     * Entrega a tentativa à fila. Se o RabbitMQ estiver fora, a tentativa fica como FAILED:
     * não gasta cota e o aluno vê a opção de pedir a correção de novo.
     */
    private EssayCorrection requestAi(EssayCorrection correction) {
        try {
            correctionProducer.publish(correction.getId());
        } catch (RuntimeException ex) {
            log.error("Não foi possível enfileirar a correção da redação {}", correction.getId(), ex);
            transactionTemplate.executeWithoutResult(status -> correctionRepository.findById(correction.getId())
                    .filter(current -> current.getAiStatus() == EssayAiStatus.PENDING)
                    .ifPresent(current -> current.setAiStatus(EssayAiStatus.FAILED)));
            correction.setAiStatus(EssayAiStatus.FAILED);
        }
        return correction;
    }

    /**
     * Numera a tentativa e grava. Dois envios simultâneos do mesmo aluno podem disputar o
     * mesmo número; a constraint única barra o segundo, que tenta mais uma vez.
     */
    private EssayCorrection saveAttempt(Supplier<EssayCorrection> factory) {
        for (int attempt = 0; ; attempt++) {
            EssayCorrection correction = factory.get();
            correction.setAttemptNumber(correctionRepository.findLastAttemptNumber(
                    correction.getStudent().getId(),
                    correction.getBaseText().getId()
            ) + 1);

            try {
                return correctionRepository.saveAndFlush(correction);
            } catch (DataIntegrityViolationException ex) {
                if (attempt == 1) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Não foi possível registrar a tentativa. Tente novamente."
                    );
                }
            }
        }
    }
}
