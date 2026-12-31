package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.AssignmentAnswerRequestDTO;
import com.schoolar.lynx.domain.dto.AssignmentAttemptDTO;
import com.schoolar.lynx.domain.dto.AssignmentItemDTO;
import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import com.schoolar.lynx.domain.enums.QuestionType;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.QuestionAssignmentAnswerRepository;
import com.schoolar.lynx.repository.QuestionAssignmentAttemptRepository;
import com.schoolar.lynx.repository.QuestionAssignmentItemRepository;
import com.schoolar.lynx.repository.QuestionAssignmentRepository;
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
class QuestionAssignmentAttemptServiceTest {

    @Mock private QuestionAssignmentRepository assignmentRepository;
    @Mock private QuestionAssignmentItemRepository itemRepository;
    @Mock private QuestionAssignmentAttemptRepository attemptRepository;
    @Mock private QuestionAssignmentAnswerRepository answerRepository;
    @Mock private QuestionAssignmentAccessService accessService;
    @Mock private AuthenticatedUserService authUserService;

    @InjectMocks
    private QuestionAssignmentAttemptService service;

    private User student;
    private CourseClass courseClass;
    private QuestionAssignment assignment;
    private QuestionAssignmentItem multipleChoice;
    private QuestionAssignmentItemAlternative correctAlternative;
    private QuestionAssignmentItemAlternative wrongAlternative;
    private QuestionAssignmentItem openQuestion;
    private List<QuestionAssignmentItem> items;

    @BeforeEach
    void setup() {
        student = User.builder().id(UUID.randomUUID()).name("Aluno").build();
        courseClass = CourseClass.builder()
                .id(UUID.randomUUID())
                .company(Company.builder().id(UUID.randomUUID()).build())
                .startDate(LocalDateTime.now().minusMonths(1))
                .build();

        assignment = QuestionAssignment.builder()
                .id(UUID.randomUUID())
                .courseClass(courseClass)
                .title("Lista 1")
                .availableFrom(LocalDateTime.now().minusHours(1))
                .availableUntil(LocalDateTime.now().plusDays(1))
                .correctionMode(AssignmentCorrectionMode.AT_END)
                .maxScore(new BigDecimal("10.00"))
                .build();

        multipleChoice = QuestionAssignmentItem.builder()
                .id(UUID.randomUUID())
                .assignment(assignment)
                .itemOrder(1)
                .questionType(QuestionType.MULTIPLE_CHOICE)
                .body("Choose")
                .build();
        wrongAlternative = QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(multipleChoice).altOrder(1).alternativeText("goed").isCorrect(false).build();
        correctAlternative = QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(multipleChoice).altOrder(2).alternativeText("went").isCorrect(true).build();
        multipleChoice.getAlternatives().addAll(List.of(wrongAlternative, correctAlternative));

        openQuestion = QuestionAssignmentItem.builder()
                .id(UUID.randomUUID())
                .assignment(assignment)
                .itemOrder(2)
                .questionType(QuestionType.ESSAY_QUESTION)
                .body("Describe")
                .expectedAnswer("Past tense")
                .build();

        items = List.of(multipleChoice, openQuestion);
    }

    // ---------- start ----------

    @Test
    void start_shouldThrowNotFound_whenStudentIsNotEnrolled() {
        when(authUserService.get()).thenReturn(student);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.isEnrolledStudent(courseClass, student.getId())).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.start(assignment.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(attemptRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_shouldThrowNotFound_whenAssignmentIsScheduled() {
        assignment.setAvailableFrom(LocalDateTime.now().plusDays(1));
        assignment.setAvailableUntil(LocalDateTime.now().plusDays(2));
        when(authUserService.get()).thenReturn(student);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.start(assignment.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void start_shouldCreateAttemptWithoutAnswerKey() {
        stubVisibleAssignment();
        when(attemptRepository.findByAssignmentIdAndStudentId(assignment.getId(), student.getId()))
                .thenReturn(Optional.empty());
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId())).thenReturn(items);

        AssignmentAttemptDTO result = service.start(assignment.getId());

        assertEquals(AssignmentAttemptStatus.IN_PROGRESS, result.status());
        assertEquals(2, result.totalCount());
        assertKeyHidden(result.items().get(0));
        assertKeyHidden(result.items().get(1));
        verify(attemptRepository).saveAndFlush(any());
    }

    @Test
    void start_shouldReturnExistingAttempt_whenAlreadyStarted() {
        QuestionAssignmentAttempt existing = attempt();
        stubVisibleAssignment();
        when(attemptRepository.findByAssignmentIdAndStudentId(assignment.getId(), student.getId()))
                .thenReturn(Optional.of(existing));
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId())).thenReturn(items);
        when(answerRepository.findAllByAttemptId(existing.getId())).thenReturn(List.of());

        AssignmentAttemptDTO result = service.start(assignment.getId());

        assertEquals(existing.getId(), result.id());
        verify(attemptRepository, never()).saveAndFlush(any());
    }

    // ---------- saveAnswer ----------

    @Test
    void saveAnswer_shouldCorrectAndRevealOnlyAnsweredItem_whenModeIsImmediate() {
        assignment.setCorrectionMode(AssignmentCorrectionMode.IMMEDIATE);
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of());

        AssignmentAttemptDTO result = service.saveAnswer(
                attempt.getId(), multipleChoice.getId(), new AssignmentAnswerRequestDTO(correctAlternative.getId(), null)
        );

        AssignmentItemDTO answered = result.items().get(0);
        assertEquals(Boolean.TRUE, answered.answer().isCorrect());
        assertEquals(Boolean.TRUE, answered.alternatives().get(1).isCorrect(), "gabarito da questão respondida");
        assertKeyHidden(result.items().get(1));
        assertEquals(1, result.correctCount());
        verify(answerRepository).save(any());
    }

    @Test
    void saveAnswer_shouldThrowBadRequest_whenChangingAnswerInImmediateMode() {
        assignment.setCorrectionMode(AssignmentCorrectionMode.IMMEDIATE);
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of(answer(attempt, multipleChoice, wrongAlternative, false)));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.saveAnswer(attempt.getId(), multipleChoice.getId(),
                        new AssignmentAnswerRequestDTO(correctAlternative.getId(), null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(answerRepository, never()).save(any());
    }

    @Test
    void saveAnswer_shouldNotCorrectNorRevealKey_whenModeIsAtEnd() {
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of());

        AssignmentAttemptDTO result = service.saveAnswer(
                attempt.getId(), multipleChoice.getId(), new AssignmentAnswerRequestDTO(correctAlternative.getId(), null)
        );

        AssignmentItemDTO answered = result.items().get(0);
        assertNull(answered.answer().isCorrect());
        assertKeyHidden(answered);
    }

    @Test
    void saveAnswer_shouldThrowBadRequest_whenAlternativeBelongsToAnotherItem() {
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.saveAnswer(attempt.getId(), multipleChoice.getId(),
                        new AssignmentAnswerRequestDTO(UUID.randomUUID(), null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(answerRepository, never()).save(any());
    }

    @Test
    void saveAnswer_shouldThrowBadRequest_whenOpenAnswerIsBlank() {
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.saveAnswer(attempt.getId(), openQuestion.getId(), new AssignmentAnswerRequestDTO(null, "  "))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void saveAnswer_shouldFinalizeAndReject_whenDeadlinePassed() {
        assignment.setAvailableUntil(LocalDateTime.now().minusMinutes(1));
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of(answer(attempt, multipleChoice, correctAlternative, null)));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.saveAnswer(attempt.getId(), openQuestion.getId(), new AssignmentAnswerRequestDTO(null, "text"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(AssignmentAttemptStatus.GRADED, attempt.getStatus());
        assertEquals(1, attempt.getCorrectCount());
        assertEquals(new BigDecimal("5.00"), attempt.getScore(), "questão sem resposta conta como erro");
        verify(answerRepository, never()).save(any());
    }

    @Test
    void saveAnswer_shouldThrowNotFound_whenAttemptBelongsToAnotherStudent() {
        QuestionAssignmentAttempt attempt = attempt();
        when(authUserService.getId()).thenReturn(UUID.randomUUID());
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.saveAnswer(attempt.getId(), multipleChoice.getId(),
                        new AssignmentAnswerRequestDTO(correctAlternative.getId(), null))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---------- submit ----------

    @Test
    void submit_shouldLeaveSubmittedAndRevealKey_whenOpenAnswerAwaitsTeacher() {
        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of(
                answer(attempt, multipleChoice, correctAlternative, null),
                openAnswer(attempt)
        ));

        AssignmentAttemptDTO result = service.submit(attempt.getId());

        assertEquals(AssignmentAttemptStatus.SUBMITTED, result.status());
        assertEquals(1, result.correctCount());
        assertNull(result.score(), "nota só existe depois da correção do professor");
        assertNotNull(result.submittedAt());
        assertEquals(Boolean.TRUE, result.items().get(0).answer().isCorrect());
        assertEquals("Past tense", result.items().get(1).expectedAnswer(), "no AT_END o gabarito aparece após o envio");
        assertNull(result.items().get(1).sourceQuestionId(), "a origem no banco não vai para o aluno");
    }

    @Test
    void submit_shouldGradeWithProportionalScore_whenOnlyMultipleChoice() {
        QuestionAssignmentItem secondChoice = QuestionAssignmentItem.builder()
                .id(UUID.randomUUID()).assignment(assignment).itemOrder(2).questionType(QuestionType.MULTIPLE_CHOICE).build();
        QuestionAssignmentItemAlternative secondWrong = QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(secondChoice).altOrder(1).alternativeText("a").isCorrect(false).build();
        secondChoice.getAlternatives().add(secondWrong);
        items = List.of(multipleChoice, secondChoice);

        QuestionAssignmentAttempt attempt = attempt();
        stubOwnAttempt(attempt, List.of(
                answer(attempt, multipleChoice, correctAlternative, null),
                answer(attempt, secondChoice, secondWrong, null)
        ));

        AssignmentAttemptDTO result = service.submit(attempt.getId());

        assertEquals(AssignmentAttemptStatus.GRADED, result.status());
        assertEquals(1, result.correctCount());
        assertEquals(5.0, result.score());
    }

    @Test
    void submit_shouldThrowBadRequest_whenAlreadySubmitted() {
        QuestionAssignmentAttempt attempt = attempt();
        attempt.setStatus(AssignmentAttemptStatus.SUBMITTED);
        when(authUserService.getId()).thenReturn(student.getId());
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.isEnrolledStudent(courseClass, student.getId())).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.submit(attempt.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    // ---------- helpers ----------

    private void stubVisibleAssignment() {
        when(authUserService.get()).thenReturn(student);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.isEnrolledStudent(courseClass, student.getId())).thenReturn(true);
    }

    private void stubOwnAttempt(QuestionAssignmentAttempt attempt, List<QuestionAssignmentAnswer> answers) {
        when(authUserService.getId()).thenReturn(student.getId());
        when(attemptRepository.findWithAssignmentById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(accessService.isEnrolledStudent(courseClass, student.getId())).thenReturn(true);
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId())).thenReturn(items);
        when(answerRepository.findAllByAttemptId(attempt.getId())).thenReturn(new ArrayList<>(answers));
    }

    private QuestionAssignmentAttempt attempt() {
        return QuestionAssignmentAttempt.builder()
                .id(UUID.randomUUID())
                .assignment(assignment)
                .student(student)
                .status(AssignmentAttemptStatus.IN_PROGRESS)
                .startedAt(LocalDateTime.now().minusMinutes(10))
                .totalCount(items.size())
                .build();
    }

    private QuestionAssignmentAnswer answer(
            QuestionAssignmentAttempt attempt,
            QuestionAssignmentItem item,
            QuestionAssignmentItemAlternative alternative,
            Boolean isCorrect
    ) {
        return QuestionAssignmentAnswer.builder()
                .id(UUID.randomUUID())
                .attempt(attempt)
                .item(item)
                .selectedAlternative(alternative)
                .isCorrect(isCorrect)
                .answeredAt(LocalDateTime.now())
                .build();
    }

    private QuestionAssignmentAnswer openAnswer(QuestionAssignmentAttempt attempt) {
        return QuestionAssignmentAnswer.builder()
                .id(UUID.randomUUID())
                .attempt(attempt)
                .item(openQuestion)
                .textAnswer("I went to the beach")
                .answeredAt(LocalDateTime.now())
                .build();
    }

    private void assertKeyHidden(AssignmentItemDTO item) {
        assertNull(item.expectedAnswer(), "expectedAnswer não pode ir para o aluno");
        item.alternatives().forEach(alternative ->
                assertNull(alternative.isCorrect(), "isCorrect não pode ir para o aluno"));
    }
}
