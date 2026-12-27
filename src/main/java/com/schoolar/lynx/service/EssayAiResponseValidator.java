package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.EssayAiCorrectionResponseDTO;
import com.schoolar.lynx.domain.enums.EssayErrorCategory;
import com.schoolar.lynx.domain.enums.EssayErrorSeverity;
import com.schoolar.lynx.domain.enums.EssayScoringMode;
import com.schoolar.lynx.domain.model.CertificationProfile;
import com.schoolar.lynx.domain.model.EssayCriterionResult;
import com.schoolar.lynx.domain.model.EssayErrorResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Trata a resposta da IA como entrada não confiável. Uma redação com prompt injection pode
 * levar o modelo a devolver notas fora da escala, critérios inventados ou textos enormes;
 * nada disso é aceito. A nota final é sempre recalculada aqui, nunca copiada da IA.
 */
@Component
public class EssayAiResponseValidator {

    static final int MAX_ERRORS = 100;
    static final int MAX_SUGGESTIONS = 5;
    static final int MAX_EXCERPT_LENGTH = 300;
    static final int MAX_COMMENT_LENGTH = 1000;
    static final int MAX_FEEDBACK_LENGTH = 3000;

    public record ValidatedCorrection(
            double aiScore,
            List<EssayCriterionResult> criteria,
            List<EssayErrorResult> errors,
            List<String> revisionSuggestions,
            String generalFeedback
    ) {
    }

    /**
     * @param answers texto de cada tarefa, por taskCode, exatamente como foi enviado à IA
     */
    public ValidatedCorrection validate(
            EssayAiCorrectionResponseDTO response,
            CertificationProfile profile,
            Map<String, String> answers
    ) {
        if (response == null) {
            throw invalid();
        }

        List<EssayCriterionResult> criteria = validateCriteria(response.criteria(), profile);
        double aiScore = profile.scoring() == EssayScoringMode.SUM
                ? sum(criteria)
                : validateGlobalScore(response.globalScore(), profile);

        return new ValidatedCorrection(
                aiScore,
                criteria,
                validateErrors(response.errors(), profile, answers),
                validateSuggestions(response.revisionSuggestions()),
                truncate(response.generalFeedback(), MAX_FEEDBACK_LENGTH)
        );
    }

    private List<EssayCriterionResult> validateCriteria(
            List<EssayAiCorrectionResponseDTO.CriterionScore> received,
            CertificationProfile profile
    ) {
        if (received == null) {
            throw invalid();
        }

        Map<String, EssayAiCorrectionResponseDTO.CriterionScore> byCode = new HashMap<>();
        for (EssayAiCorrectionResponseDTO.CriterionScore item : received) {
            if (item == null || item.code() == null || byCode.putIfAbsent(item.code(), item) != null) {
                throw invalid();
            }
        }

        // Exatamente os critérios do perfil: nem a menos, nem inventados.
        if (byCode.size() != profile.criteria().size()) {
            throw invalid();
        }

        List<EssayCriterionResult> criteria = new ArrayList<>();
        for (CertificationProfile.Criterion definition : profile.criteria()) {
            EssayAiCorrectionResponseDTO.CriterionScore item = byCode.get(definition.code());
            if (item == null) {
                throw invalid();
            }

            double score = validateScore(item.score(), definition.maxScore(), profile.scoreStep());
            criteria.add(new EssayCriterionResult(
                    definition.code(),
                    definition.taskCode(),
                    definition.label(),
                    score,
                    definition.maxScore(),
                    truncate(item.comment(), MAX_COMMENT_LENGTH)
            ));
        }
        return criteria;
    }

    private double validateGlobalScore(Double globalScore, CertificationProfile profile) {
        return validateScore(globalScore, profile.maxScore(), profile.scoreStep());
    }

    private static double validateScore(Double score, double maxScore, double step) {
        if (score == null || score.isNaN() || score < 0 || score > maxScore) {
            throw invalid();
        }

        double rounded = Math.round(score / step) * step;
        return round2(Math.min(rounded, maxScore));
    }

    private List<EssayErrorResult> validateErrors(
            List<EssayAiCorrectionResponseDTO.Error> received,
            CertificationProfile profile,
            Map<String, String> answers
    ) {
        if (received == null) {
            return List.of();
        }

        String singleTaskCode = profile.tasks().size() == 1 ? profile.tasks().getFirst().code() : null;
        Map<String, Integer> searchFrom = new HashMap<>();
        List<EssayErrorResult> errors = new ArrayList<>();

        for (EssayAiCorrectionResponseDTO.Error item : received) {
            if (errors.size() == MAX_ERRORS) {
                break;
            }
            if (item == null) {
                continue;
            }

            String taskCode = item.taskCode() != null ? item.taskCode() : singleTaskCode;
            EssayErrorCategory category = parseEnum(EssayErrorCategory.class, item.category());
            EssayErrorSeverity severity = item.severity() == null
                    ? EssayErrorSeverity.MEDIUM
                    : parseEnum(EssayErrorSeverity.class, item.severity());
            String excerpt = item.excerpt();
            String taskText = taskCode != null ? answers.get(taskCode) : null;

            if (taskText == null || category == null || severity == null
                    || excerpt == null || excerpt.isBlank() || excerpt.length() > MAX_EXCERPT_LENGTH) {
                continue;
            }

            // As posições da IA não são usadas: o trecho é localizado no texto enviado.
            // Trechos repetidos avançam para a próxima ocorrência.
            String searchKey = taskCode + "\u0000" + excerpt;
            int start = taskText.indexOf(excerpt, searchFrom.getOrDefault(searchKey, 0));
            int end = start >= 0 ? start + excerpt.length() : -1;
            if (start >= 0) {
                searchFrom.put(searchKey, end);
            }

            errors.add(new EssayErrorResult(
                    taskCode,
                    category,
                    severity,
                    excerpt,
                    start,
                    end,
                    truncate(item.suggestion(), MAX_COMMENT_LENGTH),
                    truncate(item.explanation(), MAX_COMMENT_LENGTH)
            ));
        }
        return errors;
    }

    private static List<String> validateSuggestions(List<String> received) {
        if (received == null) {
            return List.of();
        }

        return received.stream()
                .filter(Objects::nonNull)
                .map(suggestion -> truncate(suggestion, MAX_COMMENT_LENGTH))
                .filter(suggestion -> !suggestion.isEmpty())
                .limit(MAX_SUGGESTIONS)
                .toList();
    }

    private static double sum(List<EssayCriterionResult> criteria) {
        return round2(criteria.stream().mapToDouble(EssayCriterionResult::score).sum());
    }

    private static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String stripped = value.strip();
        return stripped.length() > maxLength ? stripped.substring(0, maxLength) : stripped;
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Resposta inválida do serviço de correção");
    }
}
