package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.mapper.EssayMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.utils.EssayTextSanitizer;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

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
    private final EssayCorrectionAiClient aiClient;
    private final EssayAiResponseValidator responseValidator;
    private final AuthenticatedUserService authUserService;

    public List<CertificationProfileSummaryDTO> findProfiles() {
        return profileRegistry.findAllActive()
                .stream()
                .map(EssayMapper::toProfileSummaryDTO)
                .toList();
    }

    /**
     * Sem transação de propósito: a chamada à IA pode levar dezenas de segundos e não deve
     * prender uma conexão do banco. A gravação no fim é uma operação curta e isolada.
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

        CertificationProfile.Task task = profile.tasks().getFirst();
        Language feedbackLanguage = dto.feedbackLanguage() != null ? dto.feedbackLanguage() : baseText.getLanguage();

        EssayAiCorrectionResponseDTO aiResponse = aiClient.correct(
                buildAiRequest(profile, baseText, feedbackLanguage, task.code(), text, wordCount)
        );
        EssayAiResponseValidator.ValidatedCorrection result =
                responseValidator.validate(aiResponse, profile, Map.of(task.code(), text));

        LocalDateTime now = LocalDateTime.now();
        EssayCorrection saved = saveAttempt(() -> EssayCorrection.builder()
                .student(student)
                .baseText(baseText)
                .company(company)
                .profileCode(profile.code())
                .profileVersion(profile.version())
                .language(baseText.getLanguage())
                .feedbackLanguage(feedbackLanguage)
                .targetLevel(profile.targetLevel())
                .achievedLevel(achievedLevel(profile, result.aiScore()))
                .text(text)
                .wordCount(wordCount)
                .aiScore(BigDecimal.valueOf(result.aiScore()))
                .score(BigDecimal.valueOf(result.aiScore()))
                .maxScore(BigDecimal.valueOf(profile.maxScore()))
                .eliminatory(profile.eliminatoryBelow() != null && result.aiScore() < profile.eliminatoryBelow())
                .criteria(result.criteria())
                .errors(result.errors())
                .revisionSuggestions(result.revisionSuggestions())
                .generalFeedback(result.generalFeedback())
                .correctedAt(now)
                .reviewStatus(dto.requestTeacherReview() ? EssayReviewStatus.REQUESTED : EssayReviewStatus.NOT_REQUESTED)
                .reviewRequestedAt(dto.requestTeacherReview() ? now : null)
                .build());

        return EssayMapper.toDetailDTO(saved, null);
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

    private EssayAiCorrectionRequestDTO buildAiRequest(
            CertificationProfile profile,
            EssayBaseText baseText,
            Language feedbackLanguage,
            String taskCode,
            String text,
            int wordCount
    ) {
        return new EssayAiCorrectionRequestDTO(
                baseText.getLanguage(),
                feedbackLanguage,
                new EssayAiCorrectionRequestDTO.Profile(
                        profile.code(),
                        profile.version(),
                        profile.label(),
                        profile.scoring(),
                        profile.maxScore(),
                        profile.scoreStep(),
                        profile.examinerRole(),
                        profile.tasks().stream()
                                .map(task -> new EssayAiCorrectionRequestDTO.Task(
                                        task.code(), task.label(), task.minWordCount(), task.maxWordCount()))
                                .toList(),
                        profile.criteria().stream()
                                .map(criterion -> new EssayAiCorrectionRequestDTO.Criterion(
                                        criterion.code(), criterion.taskCode(), criterion.label(),
                                        criterion.maxScore(), criterion.descriptors()))
                                .toList()
                ),
                new EssayAiCorrectionRequestDTO.BaseText(
                        baseText.getTitle(),
                        baseText.getContent(),
                        baseText.getInstructions()
                ),
                List.of(new EssayAiCorrectionRequestDTO.Answer(taskCode, text, wordCount))
        );
    }

    private static LanguageLevel achievedLevel(CertificationProfile profile, double score) {
        if (profile.levelBands() == null) {
            return null;
        }

        return profile.levelBands().stream()
                .filter(band -> score >= band.minScore())
                .max(Comparator.comparingDouble(CertificationProfile.LevelBand::minScore))
                .map(CertificationProfile.LevelBand::level)
                .orElse(null);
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
