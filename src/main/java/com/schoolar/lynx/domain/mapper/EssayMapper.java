package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.utils.EssayTextSanitizer;

import java.math.BigDecimal;
import java.util.List;

public class EssayMapper {

    private EssayMapper() {
    }

    public static EssayBaseText toEntity(EssayBaseTextRequestDTO dto, User author, Company company) {
        EssayBaseText baseText = EssayBaseText.builder()
                .author(author)
                .company(company)
                .build();
        updateEntity(baseText, dto);
        return baseText;
    }

    public static void updateEntity(EssayBaseText baseText, EssayBaseTextRequestDTO dto) {
        // Os textos do professor também vão para a IA: mesma sanitização da redação.
        baseText.setTitle(EssayTextSanitizer.sanitize(dto.title()));
        baseText.setContent(EssayTextSanitizer.sanitize(dto.content()));
        baseText.setInstructions(EssayTextSanitizer.sanitize(dto.instructions()));
        baseText.setCategory(dto.category());
        baseText.setLanguage(dto.language());
        baseText.setRecommendedLevel(dto.recommendedLevel());
        baseText.setMinWordCount(dto.minWordCount());
        baseText.setPrivacy(dto.privacy());
    }

    public static EssayBaseTextSummaryDTO toSummaryDTO(EssayBaseText baseText) {
        return new EssayBaseTextSummaryDTO(
                baseText.getId(),
                baseText.getTitle(),
                baseText.getCategory(),
                baseText.getLanguage(),
                baseText.getRecommendedLevel(),
                baseText.getMinWordCount(),
                baseText.getPrivacy(),
                baseText.getAuthor().getId(),
                baseText.getAuthor().getName(),
                baseText.getCompany().getId(),
                baseText.getCreatedAt()
        );
    }

    public static EssayBaseTextResponseDTO toResponseDTO(EssayBaseText baseText) {
        return new EssayBaseTextResponseDTO(
                baseText.getId(),
                baseText.getTitle(),
                baseText.getCategory(),
                baseText.getLanguage(),
                baseText.getRecommendedLevel(),
                baseText.getMinWordCount(),
                baseText.getPrivacy(),
                baseText.getAuthor().getId(),
                baseText.getAuthor().getName(),
                baseText.getCompany().getId(),
                baseText.getCreatedAt(),
                baseText.getContent(),
                baseText.getInstructions()
        );
    }

    public static List<EssayRubricCriterionDTO> toRubricDTO(CertificationProfile profile) {
        return profile.criteria().stream()
                .map(criterion -> new EssayRubricCriterionDTO(criterion.code(), criterion.label(), criterion.maxScore()))
                .toList();
    }

    public static CertificationProfileSummaryDTO toProfileSummaryDTO(CertificationProfile profile) {
        return new CertificationProfileSummaryDTO(
                profile.code(),
                profile.label(),
                profile.language(),
                profile.targetLevel(),
                profile.maxScore()
        );
    }

    public static EssayCorrectionSummaryDTO toSummaryDTO(EssayCorrection correction, String className) {
        return new EssayCorrectionSummaryDTO(
                correction.getId(),
                correction.getBaseText().getId(),
                correction.getBaseText().getTitle(),
                correction.getStudent().getId(),
                correction.getStudent().getName(),
                className,
                correction.getLanguage(),
                correction.getAttemptNumber(),
                correction.getWordCount(),
                toDouble(correction.getAiScore()),
                toDouble(correction.getScore()),
                correction.getMaxScore().doubleValue(),
                correction.getCorrectedAt(),
                correction.getAiStatus(),
                correction.getCreatedAt(),
                correction.getReviewStatus(),
                correction.getReviewRequestedAt()
        );
    }

    public static EssayCorrectionDetailDTO toDetailDTO(EssayCorrection correction, String className) {
        return toDetailDTO(correction, className, List.of());
    }

    public static EssayCorrectionDetailDTO toDetailDTO(
            EssayCorrection correction,
            String className,
            List<EssayRubricCriterionDTO> rubric
    ) {
        EssayBaseText baseText = correction.getBaseText();

        return new EssayCorrectionDetailDTO(
                correction.getId(),
                baseText.getId(),
                baseText.getTitle(),
                correction.getStudent().getId(),
                correction.getStudent().getName(),
                className,
                correction.getLanguage(),
                correction.getFeedbackLanguage(),
                correction.getAttemptNumber(),
                correction.getWordCount(),
                toDouble(correction.getAiScore()),
                toDouble(correction.getScore()),
                correction.getMaxScore().doubleValue(),
                correction.isEliminatory(),
                correction.getProfileCode(),
                correction.getProfileVersion(),
                correction.getTargetLevel(),
                correction.getAchievedLevel(),
                correction.getCorrectedAt(),
                correction.getAiStatus(),
                correction.getCreatedAt(),
                correction.isRequestTeacherReview(),
                correction.getReviewStatus(),
                correction.getReviewRequestedAt(),
                baseText.getInstructions(),
                baseText.getMinWordCount(),
                correction.getText(),
                correction.getCriteria(),
                correction.getErrors(),
                correction.getRevisionSuggestions(),
                correction.getGeneralFeedback(),
                toTeacherReviewDTO(correction),
                rubric
        );
    }

    private static Double toDouble(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    private static EssayTeacherReviewDTO toTeacherReviewDTO(EssayCorrection correction) {
        EssayTeacherReview review = correction.getTeacherReview();
        if (review == null) {
            return null;
        }

        return new EssayTeacherReviewDTO(
                correction.getReviewer() != null ? correction.getReviewer().getName() : null,
                correction.getScore().doubleValue(),
                review.criteria(),
                review.comments(),
                review.generalComment(),
                correction.getReviewedAt()
        );
    }
}
