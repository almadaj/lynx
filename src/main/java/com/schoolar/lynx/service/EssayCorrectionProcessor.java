package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayAiCorrectionRequestDTO;
import com.schoolar.lynx.domain.dto.EssayAiCorrectionResponseDTO;
import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.CertificationProfile;
import com.schoolar.lynx.domain.model.EssayBaseText;
import com.schoolar.lynx.domain.model.EssayCorrection;
import com.schoolar.lynx.notification.application.handler.EssayCorrectionFinishedHandler;
import com.schoolar.lynx.repository.EssayCorrectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Corrige em segundo plano uma tentativa PENDING, chamado pelo consumer da fila de correção.
 * Não usa o usuário autenticado: roda fora de uma requisição.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EssayCorrectionProcessor {

    private final EssayCorrectionRepository correctionRepository;
    private final CertificationProfileRegistry profileRegistry;
    private final EssayCorrectionAiClient aiClient;
    private final EssayAiResponseValidator responseValidator;
    private final EssayCorrectionFinishedHandler finishedHandler;
    private final TransactionTemplate transactionTemplate;

    /**
     * A chamada à IA fica fora de transação, para não prender uma conexão do banco por dezenas
     * de segundos. Qualquer falha da IA ou da validação encerra a tentativa como FAILED, sem
     * repetir a mensagem: o aluno decide se tenta de novo.
     */
    public void process(UUID correctionId) {
        EssayCorrection correction = correctionRepository.findForProcessingById(correctionId).orElse(null);
        if (correction == null || correction.getAiStatus() != EssayAiStatus.PENDING) {
            // Tentativa excluída ou mensagem repetida: nada a fazer
            return;
        }

        Consumer<EssayCorrection> outcome;
        try {
            CertificationProfile profile = profileRegistry
                    .find(correction.getProfileCode(), correction.getProfileVersion())
                    .orElseThrow(() -> new IllegalStateException("Perfil de certificação indisponível"));
            EssayAiResponseValidator.ValidatedCorrection result = correct(correction, profile);
            outcome = current -> applyResult(current, profile, result);
        } catch (RuntimeException ex) {
            log.warn("Falha na correção da redação {}: {}", correctionId, ex.getMessage());
            outcome = current -> current.setAiStatus(EssayAiStatus.FAILED);
        }

        finish(correctionId, outcome);
    }

    /**
     * Relê a tentativa antes de gravar: enquanto a IA trabalhava, o professor pode ter revisado
     * ou o aluno pode ter desistido do pedido ao professor. A notificação sai depois do commit.
     */
    private void finish(UUID correctionId, Consumer<EssayCorrection> outcome) {
        transactionTemplate.executeWithoutResult(status -> correctionRepository
                .findForProcessingById(correctionId)
                .filter(current -> current.getAiStatus() == EssayAiStatus.PENDING)
                .ifPresent(current -> {
                    outcome.accept(current);
                    finishedHandler.notifyStudent(current);
                }));
    }

    private EssayAiResponseValidator.ValidatedCorrection correct(EssayCorrection correction, CertificationProfile profile) {
        CertificationProfile.Task task = profile.tasks().getFirst();

        EssayAiCorrectionResponseDTO aiResponse = aiClient.correct(buildAiRequest(profile, correction, task.code()));
        return responseValidator.validate(aiResponse, profile, Map.of(task.code(), correction.getText()));
    }

    private static void applyResult(
            EssayCorrection correction,
            CertificationProfile profile,
            EssayAiResponseValidator.ValidatedCorrection result
    ) {
        LocalDateTime now = LocalDateTime.now();
        BigDecimal aiScore = BigDecimal.valueOf(result.aiScore());

        correction.setAiStatus(EssayAiStatus.COMPLETED);
        correction.setAiScore(aiScore);
        // Se o professor já revisou, a nota dele prevalece
        if (correction.getTeacherReview() == null) {
            correction.setScore(aiScore);
        }
        correction.setAchievedLevel(achievedLevel(profile, result.aiScore()));
        correction.setEliminatory(profile.eliminatoryBelow() != null && result.aiScore() < profile.eliminatoryBelow());
        correction.setCriteria(result.criteria());
        correction.setErrors(result.errors());
        correction.setRevisionSuggestions(result.revisionSuggestions());
        correction.setGeneralFeedback(result.generalFeedback());
        correction.setCorrectedAt(now);

        if (correction.isRequestTeacherReview() && correction.getReviewStatus() == EssayReviewStatus.NOT_REQUESTED) {
            correction.setReviewStatus(EssayReviewStatus.REQUESTED);
            correction.setReviewRequestedAt(now);
        }
    }

    private static EssayAiCorrectionRequestDTO buildAiRequest(
            CertificationProfile profile,
            EssayCorrection correction,
            String taskCode
    ) {
        EssayBaseText baseText = correction.getBaseText();

        return new EssayAiCorrectionRequestDTO(
                correction.getLanguage(),
                correction.getFeedbackLanguage(),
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
                List.of(new EssayAiCorrectionRequestDTO.Answer(taskCode, correction.getText(), correction.getWordCount()))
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
}
