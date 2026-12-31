package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.AssignmentAttemptDTO;
import com.schoolar.lynx.domain.dto.AssignmentAttemptSummaryDTO;
import com.schoolar.lynx.domain.dto.AssignmentReviewRequestDTO;
import com.schoolar.lynx.domain.dto.AssignmentReviewRequestDTO.AnswerReview;
import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import com.schoolar.lynx.domain.enums.QuestionType;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.QuestionAssignmentAnswerRepository;
import com.schoolar.lynx.repository.QuestionAssignmentAttemptRepository;
import com.schoolar.lynx.repository.QuestionAssignmentItemRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionAssignmentReviewServiceTest {

    @Mock private QuestionAssignmentService assignmentService;
    @Mock private QuestionAssignmentAttemptService attemptService;
    @Mock private QuestionAssignmentItemRepository itemRepository;
    @Mock private QuestionAssignmentAttemptRepository attemptRepository;
    @Mock private QuestionAssignmentAnswerRepository answerRepository;
    @Mock private CourseClassRepository courseClassRepository;
    @Mock private QuestionAssignmentAccessService accessService;
    @Mock private AuthenticatedUserService authUserService;

    @InjectMocks
    private QuestionAssignmentReviewService service;

    private User teacher;
    private User student;
    private CourseClass courseClass;
    private QuestionAssignment assignment;
    private QuestionAssignmentItem multipleChoice;
    private QuestionAssignmentItem openQuestion;
    private QuestionAssignmentAttempt attempt;
    private QuestionAssignmentAnswer choiceAnswer;
    private QuestionAssignmentAnswer openAnswer;

    @BeforeEach
    void setup() {
        teacher = User.builder().id(UUID.randomUUID()).name("Professora").build();
        student = User.builder().id(UUID.randomUUID()).name("Aluno").isActive(true).build();
        courseClass = CourseClass.builder()
                .id(UUID.randomUUID())
                .company(Company.builder().id(UUID.randomUUID()).build())
                .teacher(teacher)
                .startDate(LocalDateTime.now().minusMonths(1))
                .build();

        assignment = QuestionAssignment.builder()
                .id(UUID.randomUUID())
                .courseClass(courseClass)
                .title("Lista 1")
                .availableFrom(LocalDateTime.now().minusDays(1))
                .availableUntil(LocalDateTime.now().plusDays(1))
                .correctionMode(AssignmentCorrectionMode.AT_END)
                .maxScore(new BigDecimal("10.00"))
                .build();

        multipleChoice = QuestionAssignmentItem.builder()
                .id(UUID.randomUUID()).assignment(assignment).itemOrder(1).questionType(QuestionType.MULTIPLE_CHOICE)
                .sourceQuestion(Question.builder().id(UUID.randomUUID()).build()).build();
        QuestionAssignmentItemAlternative correct = QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(multipleChoice).altOrder(1).alternativeText("went").isCorrect(true).build();
        multipleChoice.getAlternatives().add(correct);

        openQuestion = QuestionAssignmentItem.builder()
                .id(UUID.randomUUID()).assignment(assignment).itemOrder(2).questionType(QuestionType.ESSAY_QUESTION)
                .sourceQuestion(Question.builder().id(UUID.randomUUID()).build())
                .expectedAnswer("Past tense").build();

        attempt = QuestionAssignmentAttempt.builder()
                .id(UUID.randomUUID())
                .assignment(assignment)
                .student(student)
                .status(AssignmentAttemptStatus.SUBMITTED)
                .startedAt(LocalDateTime.now().minusHours(1))
                .submittedAt(LocalDateTime.now())
                .correctCount(1)
                .totalCount(2)
                .build();

        choiceAnswer = QuestionAssignmentAnswer.builder()
                .id(UUID.randomUUID()).attempt(attempt).item(multipleChoice).selectedAlternative(correct)
                .isCorrect(true).answeredAt(LocalDateTime.now()).build();
        openAnswer = QuestionAssignmentAnswer.builder()
                .id(UUID.randomUUID()).attempt(attempt).item(openQuestion).textAnswer("I went")
                .answeredAt(LocalDateTime.now()).build();
    }

    // ---------- review ----------

    @Test
    void review_shouldGradeOpenAnswerAndComputeScore() {
        stubReview();

        AssignmentAttemptDTO result = service.review(attempt.getId(), new AssignmentReviewRequestDTO(
                List.of(new AnswerReview(openQuestion.getId(), true, "Bom uso do passado")),
                "Ótimo trabalho"
        ));

        assertEquals(AssignmentAttemptStatus.GRADED, result.status());
        assertEquals(2, result.correctCount());
        assertEquals(10.0, result.score());
        assertEquals("Ótimo trabalho", result.generalComment());
        assertEquals("Bom uso do passado", openAnswer.getTeacherComment());
        assertEquals(teacher, openAnswer.getReviewer());
        assertEquals(teacher, attempt.getReviewer());
    }

    @Test
    void review_shouldKeepSubmitted_whenOnlyCommentIsGiven() {
        stubReview();

        AssignmentAttemptDTO result = service.review(attempt.getId(), new AssignmentReviewRequestDTO(
                List.of(new AnswerReview(choiceAnswer.getItem().getId(), null, "Correto")),
                null
        ));

        assertEquals(AssignmentAttemptStatus.SUBMITTED, result.status());
        assertNull(result.score());
        assertEquals("Correto", choiceAnswer.getTeacherComment());
    }

    @Test
    void review_shouldThrowBadRequest_whenChangingMultipleChoiceCorrection() {
        stubReview();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review(attempt.getId(), new AssignmentReviewRequestDTO(
                        List.of(new AnswerReview(multipleChoice.getId(), false, null)), null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(choiceAnswer.getIsCorrect());
    }

    @Test
    void review_shouldThrowBadRequest_whenAttemptIsInProgress() {
        attempt.setStatus(AssignmentAttemptStatus.IN_PROGRESS);
        stubReview();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review(attempt.getId(), new AssignmentReviewRequestDTO(List.of(), null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void review_shouldThrowNotFound_whenUserCannotManageClass() {
        when(authUserService.get()).thenReturn(teacher);
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review(attempt.getId(), new AssignmentReviewRequestDTO(List.of(), null))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(answerRepository);
    }

    @Test
    void review_shouldThrowNotFound_whenStudentTriesToReviewOwnAttempt() {
        when(authUserService.get()).thenReturn(student);
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.review(attempt.getId(), new AssignmentReviewRequestDTO(List.of(), null))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---------- findAttempt ----------

    @Test
    void findAttempt_shouldHideKeyForOwner_whenAttemptIsInProgressAtEnd() {
        attempt.setStatus(AssignmentAttemptStatus.IN_PROGRESS);
        openAnswer.setIsCorrect(null);
        when(authUserService.getId()).thenReturn(student.getId());
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.canManage(courseClass, student.getId())).thenReturn(false);
        when(accessService.isEnrolledStudent(courseClass, student.getId())).thenReturn(true);
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId()))
                .thenReturn(List.of(multipleChoice, openQuestion));
        when(answerRepository.findAllByAttemptId(attempt.getId())).thenReturn(List.of(openAnswer));

        AssignmentAttemptDTO result = service.findAttempt(attempt.getId());

        assertNull(result.items().get(0).alternatives().get(0).isCorrect());
        assertNull(result.items().get(1).expectedAnswer());
    }

    @Test
    void findAttempt_shouldThrowNotFound_whenUserIsNeitherReviewerNorOwner() {
        UUID outsiderId = UUID.randomUUID();
        when(authUserService.getId()).thenReturn(outsiderId);
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.canManage(courseClass, outsiderId)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findAttempt(attempt.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---------- findAttempts ----------

    @Test
    void findAttempts_shouldListStudentsWhoHaveNotStarted() {
        User absent = User.builder().id(UUID.randomUUID()).name("Bruna").isActive(true).build();
        courseClass.setStudents(List.of(enrollment(student), enrollment(absent)));

        when(authUserService.getId()).thenReturn(teacher.getId());
        when(assignmentService.findManageable(assignment.getId(), teacher.getId())).thenReturn(assignment);
        when(attemptRepository.findAllByAssignmentId(assignment.getId())).thenReturn(List.of(attempt));
        when(answerRepository.countPendingByAssignmentId(assignment.getId())).thenReturn(List.of(pending(attempt.getId(), 1L)));
        when(courseClassRepository.findByIdWithStudents(courseClass.getId())).thenReturn(Optional.of(courseClass));

        List<AssignmentAttemptSummaryDTO> rows = service.findAttempts(assignment.getId());

        assertEquals(2, rows.size());
        assertEquals("Aluno", rows.get(0).studentName());
        assertEquals(AssignmentAttemptStatus.SUBMITTED, rows.get(0).status());
        assertEquals(1, rows.get(0).pendingReviewCount());
        assertEquals("Bruna", rows.get(1).studentName());
        assertNull(rows.get(1).status(), "aluno que não iniciou");
        verify(attemptService, never()).finalizeIfExpired(any(), any(), any());
    }

    // ---------- helpers ----------

    private void stubReview() {
        when(authUserService.get()).thenReturn(teacher);
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId()))
                .thenReturn(List.of(multipleChoice, openQuestion));
        when(answerRepository.findAllByAttemptId(attempt.getId()))
                .thenReturn(new ArrayList<>(List.of(choiceAnswer, openAnswer)));
    }

    private CourseClassStudent enrollment(User user) {
        CourseClassStudent enrollment = new CourseClassStudent();
        enrollment.setCourseClass(courseClass);
        enrollment.setStudent(user);
        return enrollment;
    }

    private QuestionAssignmentAnswerRepository.PendingCount pending(UUID attemptId, Long total) {
        return new QuestionAssignmentAnswerRepository.PendingCount() {
            public UUID getAttemptId() { return attemptId; }
            public Long getTotal() { return total; }
        };
    }
}
