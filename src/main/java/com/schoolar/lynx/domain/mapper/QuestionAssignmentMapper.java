package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentAvailability;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import com.schoolar.lynx.domain.model.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Concentra a regra de quando o gabarito (expectedAnswer e isCorrect das alternativas) pode ir para o aluno.
 */
public class QuestionAssignmentMapper {

    public static QuestionAssignmentSummaryDTO toSummaryDTO(
            QuestionAssignment assignment,
            int itemCount,
            QuestionAssignmentAttempt attempt
    ) {
        return new QuestionAssignmentSummaryDTO(
                assignment.getId(),
                assignment.getCourseClass().getId(),
                assignment.getTitle(),
                assignment.getDescription(),
                assignment.getAvailableFrom(),
                assignment.getAvailableUntil(),
                availability(assignment),
                assignment.getCorrectionMode(),
                toDouble(assignment.getMaxScore()),
                itemCount,
                attempt != null ? attempt.getId() : null,
                attempt != null ? attempt.getStatus() : null,
                attempt != null ? attempt.getCorrectCount() : null,
                attempt != null ? toDouble(attempt.getScore()) : null
        );
    }

    public static QuestionAssignmentDetailDTO toDetailDTO(
            QuestionAssignment assignment,
            List<QuestionAssignmentItem> items
    ) {
        return new QuestionAssignmentDetailDTO(
                assignment.getId(),
                assignment.getCourseClass().getId(),
                assignment.getCourseClass().getName(),
                assignment.getAuthor().getId(),
                assignment.getAuthor().getName(),
                assignment.getTitle(),
                assignment.getDescription(),
                assignment.getAvailableFrom(),
                assignment.getAvailableUntil(),
                availability(assignment),
                assignment.getCorrectionMode(),
                toDouble(assignment.getMaxScore()),
                assignment.getCreatedAt(),
                items.stream().map(item -> toItemDTO(item, null, true, true)).toList()
        );
    }

    /**
     * @param reviewerView true para o professor, que sempre vê o gabarito.
     */
    public static AssignmentAttemptDTO toAttemptDTO(
            QuestionAssignmentAttempt attempt,
            List<QuestionAssignmentItem> items,
            Map<UUID, QuestionAssignmentAnswer> answersByItemId,
            boolean reviewerView
    ) {
        QuestionAssignment assignment = attempt.getAssignment();

        List<AssignmentItemDTO> itemDTOs = items.stream()
                .map(item -> {
                    QuestionAssignmentAnswer answer = answersByItemId.get(item.getId());
                    boolean revealKey = reviewerView || canRevealKey(assignment, attempt, answer);
                    return toItemDTO(item, answer, revealKey, reviewerView);
                })
                .toList();

        return new AssignmentAttemptDTO(
                attempt.getId(),
                assignment.getId(),
                assignment.getTitle(),
                assignment.getCorrectionMode(),
                assignment.getAvailableUntil(),
                attempt.getStudent().getId(),
                attempt.getStudent().getName(),
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                attempt.getCorrectCount(),
                attempt.getTotalCount(),
                toDouble(attempt.getScore()),
                toDouble(assignment.getMaxScore()),
                attempt.getGeneralComment(),
                attempt.getReviewedAt(),
                itemDTOs
        );
    }

    /**
     * Depois do envio o gabarito é sempre mostrado. Antes, só no modo IMMEDIATE e apenas da questão já respondida.
     */
    static boolean canRevealKey(
            QuestionAssignment assignment,
            QuestionAssignmentAttempt attempt,
            QuestionAssignmentAnswer answer
    ) {
        if (attempt.getStatus() != AssignmentAttemptStatus.IN_PROGRESS) {
            return true;
        }

        return assignment.getCorrectionMode() == AssignmentCorrectionMode.IMMEDIATE && answer != null;
    }

    public static AssignmentAvailability availability(QuestionAssignment assignment) {
        if (!assignment.hasStarted()) {
            return AssignmentAvailability.SCHEDULED;
        }

        return assignment.isClosed() ? AssignmentAvailability.CLOSED : AssignmentAvailability.OPEN;
    }

    private static AssignmentItemDTO toItemDTO(
            QuestionAssignmentItem item,
            QuestionAssignmentAnswer answer,
            boolean revealKey,
            boolean reviewerView
    ) {
        List<AssignmentAlternativeDTO> alternatives = item.getAlternatives().stream()
                .map(alternative -> new AssignmentAlternativeDTO(
                        alternative.getId(),
                        alternative.getAltOrder(),
                        alternative.getAlternativeText(),
                        revealKey ? alternative.isCorrect() : null
                ))
                .toList();

        return new AssignmentItemDTO(
                item.getId(),
                reviewerView ? item.getSourceQuestion().getId() : null,
                item.getItemOrder(),
                item.getQuestionType(),
                item.getHeader(),
                item.getBody(),
                item.getFooter(),
                revealKey ? item.getExpectedAnswer() : null,
                alternatives,
                answer != null ? toAnswerDTO(answer) : null
        );
    }

    private static AssignmentAnswerDTO toAnswerDTO(QuestionAssignmentAnswer answer) {
        return new AssignmentAnswerDTO(
                answer.getId(),
                answer.getSelectedAlternative() != null ? answer.getSelectedAlternative().getId() : null,
                answer.getTextAnswer(),
                answer.getIsCorrect(),
                answer.getTeacherComment(),
                answer.getAnsweredAt(),
                answer.getReviewedAt()
        );
    }

    private static Double toDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }
}
