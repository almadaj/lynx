package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.AssignmentAttemptDTO;
import com.schoolar.lynx.domain.dto.AssignmentAttemptSummaryDTO;
import com.schoolar.lynx.domain.dto.AssignmentReviewRequestDTO;
import com.schoolar.lynx.domain.dto.AssignmentReviewRequestDTO.AnswerReview;
import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.*;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Acompanhamento e correção das tentativas pelo professor da turma ou por HEADTEACHER+.
 * Questões abertas são corrigidas aqui (certo ou errado); a múltipla escolha é sempre automática.
 */
@Service
@RequiredArgsConstructor
public class QuestionAssignmentReviewService {

    private final QuestionAssignmentService assignmentService;
    private final QuestionAssignmentAttemptService attemptService;
    private final QuestionAssignmentItemRepository itemRepository;
    private final QuestionAssignmentAttemptRepository attemptRepository;
    private final QuestionAssignmentAnswerRepository answerRepository;
    private final CourseClassRepository courseClassRepository;
    private final QuestionAssignmentAccessService accessService;
    private final AuthenticatedUserService authUserService;

    /**
     * Uma linha por aluno da turma, inclusive quem ainda não iniciou, mais tentativas de alunos que saíram da turma.
     * Não é readOnly: tentativas com prazo vencido são finalizadas aqui.
     */
    @Transactional
    public List<AssignmentAttemptSummaryDTO> findAttempts(UUID assignmentId) {
        QuestionAssignment assignment = assignmentService.findManageable(assignmentId, authUserService.getId());

        List<QuestionAssignmentAttempt> attempts = attemptRepository.findAllByAssignmentId(assignmentId);
        finalizeExpired(assignment, attempts);

        Map<UUID, QuestionAssignmentAttempt> attemptsByStudent = attempts.stream()
                .collect(Collectors.toMap(attempt -> attempt.getStudent().getId(), Function.identity()));

        Map<UUID, Long> pendingByAttempt = answerRepository.countPendingByAssignmentId(assignmentId).stream()
                .collect(Collectors.toMap(
                        QuestionAssignmentAnswerRepository.PendingCount::getAttemptId,
                        QuestionAssignmentAnswerRepository.PendingCount::getTotal
                ));

        List<User> enrolledStudents = courseClassRepository.findByIdWithStudents(assignment.getCourseClass().getId())
                .map(course -> course.getStudents().stream()
                        .map(CourseClassStudent::getStudent)
                        .filter(User::isActive)
                        .toList())
                .orElse(List.of());

        Set<UUID> listed = new HashSet<>();
        List<AssignmentAttemptSummaryDTO> rows = new ArrayList<>();

        for (User student : enrolledStudents) {
            if (listed.add(student.getId())) {
                rows.add(toSummary(student, attemptsByStudent.get(student.getId()), pendingByAttempt));
            }
        }

        for (QuestionAssignmentAttempt attempt : attempts) {
            if (listed.add(attempt.getStudent().getId())) {
                rows.add(toSummary(attempt.getStudent(), attempt, pendingByAttempt));
            }
        }

        rows.sort(Comparator.comparing(
                AssignmentAttemptSummaryDTO::studentName,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
        ));

        return rows;
    }

    /**
     * Professor que gerencia a turma vê o gabarito completo; o aluno dono vê a própria tentativa com a regra do modo.
     */
    @Transactional
    public AssignmentAttemptDTO findAttempt(UUID attemptId) {
        UUID userId = authUserService.getId();

        QuestionAssignmentAttempt attempt = attemptRepository.findWithAssignmentById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tentativa não encontrada"));

        CourseClass courseClass = attempt.getAssignment().getCourseClass();
        boolean reviewer = accessService.canManage(courseClass, userId);
        boolean owner = attempt.getStudent().getId().equals(userId)
                && accessService.isEnrolledStudent(courseClass, userId);

        if (!reviewer && !owner) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tentativa não encontrada");
        }

        List<QuestionAssignmentItem> items =
                itemRepository.findAllWithAlternativesByAssignmentId(attempt.getAssignment().getId());
        List<QuestionAssignmentAnswer> answers = answerRepository.findAllByAttemptId(attemptId);

        attemptService.finalizeIfExpired(attempt, items, answers);

        return QuestionAssignmentAttemptService.toView(attempt, items, answers, reviewer);
    }

    /**
     * Pode ser refeita depois de GRADED para ajustar correções e comentários.
     */
    @Transactional
    public AssignmentAttemptDTO review(UUID attemptId, AssignmentReviewRequestDTO dto) {
        User reviewer = authUserService.get();

        QuestionAssignmentAttempt attempt = attemptRepository.findWithAssignmentById(attemptId)
                .filter(candidate -> !candidate.getStudent().getId().equals(reviewer.getId()))
                .filter(candidate -> accessService.canManage(candidate.getAssignment().getCourseClass(), reviewer.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tentativa não encontrada"));

        List<QuestionAssignmentItem> items =
                itemRepository.findAllWithAlternativesByAssignmentId(attempt.getAssignment().getId());
        List<QuestionAssignmentAnswer> answers = answerRepository.findAllByAttemptId(attemptId);

        attemptService.finalizeIfExpired(attempt, items, answers);

        if (attempt.getStatus() == AssignmentAttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A tentativa ainda não foi enviada");
        }

        Map<UUID, QuestionAssignmentItem> itemsById = items.stream()
                .collect(Collectors.toMap(QuestionAssignmentItem::getId, Function.identity()));
        Map<UUID, QuestionAssignmentAnswer> answersByItemId = answers.stream()
                .collect(Collectors.toMap(answer -> answer.getItem().getId(), Function.identity()));

        Set<UUID> reviewedItems = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();

        for (AnswerReview review : dto.answers()) {
            if (!reviewedItems.add(review.itemId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Questão repetida na correção");
            }

            QuestionAssignmentItem item = itemsById.get(review.itemId());

            if (item == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Questão não pertence à lista");
            }

            QuestionAssignmentAnswer answer = answersByItemId.get(item.getId());

            if (answer == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Questão sem resposta do aluno");
            }

            if (review.isCorrect() != null) {
                if (item.isMultipleChoice()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "A correção da múltipla escolha é automática"
                    );
                }

                answer.setIsCorrect(review.isCorrect());
            }

            answer.setTeacherComment(blankToNull(review.comment()));
            answer.setReviewer(reviewer);
            answer.setReviewedAt(now);
        }

        attempt.setGeneralComment(blankToNull(dto.generalComment()));
        attempt.setReviewer(reviewer);
        attempt.setReviewedAt(now);
        attempt.applyCorrection(answers, attempt.getAssignment().getMaxScore());

        return QuestionAssignmentAttemptService.toView(attempt, items, answers, true);
    }

    private void finalizeExpired(QuestionAssignment assignment, List<QuestionAssignmentAttempt> attempts) {
        List<QuestionAssignmentAttempt> expired = attempts.stream()
                .filter(attempt -> attempt.getStatus() == AssignmentAttemptStatus.IN_PROGRESS)
                .toList();

        if (expired.isEmpty() || !assignment.isClosed()) {
            return;
        }

        List<QuestionAssignmentItem> items = itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId());

        for (QuestionAssignmentAttempt attempt : expired) {
            attemptService.finalizeIfExpired(attempt, items, answerRepository.findAllByAttemptId(attempt.getId()));
        }
    }

    private AssignmentAttemptSummaryDTO toSummary(
            User student,
            QuestionAssignmentAttempt attempt,
            Map<UUID, Long> pendingByAttempt
    ) {
        if (attempt == null) {
            return new AssignmentAttemptSummaryDTO(null, student.getId(), student.getName(),
                    null, null, null, null, null, 0);
        }

        int pending = attempt.getStatus() == AssignmentAttemptStatus.SUBMITTED
                ? pendingByAttempt.getOrDefault(attempt.getId(), 0L).intValue()
                : 0;

        return new AssignmentAttemptSummaryDTO(
                attempt.getId(),
                student.getId(),
                student.getName(),
                attempt.getStatus(),
                attempt.getSubmittedAt(),
                attempt.getCorrectCount(),
                attempt.getTotalCount(),
                attempt.getScore() != null ? attempt.getScore().doubleValue() : null,
                pending
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
