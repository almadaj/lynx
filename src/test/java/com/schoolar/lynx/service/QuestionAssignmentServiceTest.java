package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.AssignmentItemDTO;
import com.schoolar.lynx.domain.dto.QuestionAssignmentDetailDTO;
import com.schoolar.lynx.domain.dto.QuestionAssignmentRequestDTO;
import com.schoolar.lynx.domain.enums.*;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.*;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionAssignmentServiceTest {

    @Mock private QuestionAssignmentRepository assignmentRepository;
    @Mock private QuestionAssignmentItemRepository itemRepository;
    @Mock private QuestionAssignmentAttemptRepository attemptRepository;
    @Mock private QuestionAssignmentAnswerRepository answerRepository;
    @Mock private CourseClassRepository courseClassRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionAlternativesRepository alternativesRepository;
    @Mock private QuestionService questionService;
    @Mock private QuestionAssignmentAccessService accessService;
    @Mock private AuthenticatedUserService authUserService;

    @InjectMocks
    private QuestionAssignmentService service;

    private User teacher;
    private CourseClass courseClass;
    private Question multipleChoice;
    private Question openQuestion;
    private List<QuestionAlternatives> alternatives;

    @BeforeEach
    void setup() {
        teacher = User.builder().id(UUID.randomUUID()).name("Professora").build();
        Company company = Company.builder().id(UUID.randomUUID()).build();

        courseClass = CourseClass.builder()
                .id(UUID.randomUUID())
                .name("Inglês B1")
                .company(company)
                .teacher(teacher)
                .startDate(LocalDateTime.now().minusMonths(1))
                .build();

        multipleChoice = Question.builder()
                .id(UUID.randomUUID())
                .author(teacher)
                .company(company)
                .questionType(QuestionType.MULTIPLE_CHOICE)
                .body("Choose the correct verb")
                .build();

        openQuestion = Question.builder()
                .id(UUID.randomUUID())
                .author(teacher)
                .company(company)
                .questionType(QuestionType.ESSAY_QUESTION)
                .body("Describe your weekend")
                .expectedAnswer("Past tense")
                .build();

        alternatives = List.of(
                QuestionAlternatives.builder().question(multipleChoice).altOrder(2).alternativeText("went").isCorrect(true).build(),
                QuestionAlternatives.builder().question(multipleChoice).altOrder(1).alternativeText("goed").isCorrect(false).build()
        );
    }

    // ---------- create ----------

    @Test
    void deleteAllByCourseClassShouldRemoveAnswersAttemptsAndListsInOrder() {
        UUID courseClassId = UUID.randomUUID();

        service.deleteAllByCourseClass(courseClassId);

        InOrder order = inOrder(answerRepository, attemptRepository, assignmentRepository);
        order.verify(answerRepository).deleteAllByCourseClassId(courseClassId);
        order.verify(attemptRepository).deleteAllByCourseClassId(courseClassId);
        order.verify(assignmentRepository).deleteAllByCourseClassId(courseClassId);
    }

    @Test
    void create_shouldCopyQuestionsInOrder_whenTeacherManagesClass() {
        stubCreate();
        when(questionService.canAccess(any(), eq(teacher))).thenReturn(true);
        when(assignmentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        QuestionAssignmentDetailDTO result = service.create(request(List.of(openQuestion.getId(), multipleChoice.getId())));

        assertEquals(2, result.items().size());

        AssignmentItemDTO first = result.items().get(0);
        assertEquals(1, first.itemOrder());
        assertEquals(QuestionType.ESSAY_QUESTION, first.questionType());
        assertEquals("Past tense", first.expectedAnswer(), "o professor vê o gabarito");
        assertEquals(openQuestion.getId(), first.sourceQuestionId(), "o professor precisa da origem para editar");

        AssignmentItemDTO second = result.items().get(1);
        assertEquals(2, second.itemOrder());
        assertEquals(List.of("goed", "went"), second.alternatives().stream().map(a -> a.alternativeText()).toList());
        assertEquals(Boolean.TRUE, second.alternatives().get(1).isCorrect());
    }

    @Test
    void create_shouldAcceptAssignmentWithoutDeadline() {
        stubCreate();
        when(questionService.canAccess(any(), eq(teacher))).thenReturn(true);
        when(assignmentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime from = LocalDateTime.now().plusDays(1);
        QuestionAssignmentDetailDTO result = service.create(new QuestionAssignmentRequestDTO(
                courseClass.getId(), "Lista 1", null, from, null,
                AssignmentCorrectionMode.AT_END, null, List.of(openQuestion.getId())
        ));

        assertNull(result.availableUntil(), "sem prazo, a lista encerra junto com a turma");
    }

    @Test
    void create_shouldThrowNotFound_whenUserCannotManageClass() {
        when(authUserService.get()).thenReturn(teacher);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request(List.of(multipleChoice.getId())))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    void create_shouldThrowBadRequest_whenDeadlineIsBeforeOpening() {
        when(authUserService.get()).thenReturn(teacher);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);

        LocalDateTime from = LocalDateTime.now().plusDays(2);
        QuestionAssignmentRequestDTO dto = new QuestionAssignmentRequestDTO(
                courseClass.getId(), "Lista 1", null, from, from.minusDays(1),
                AssignmentCorrectionMode.AT_END, null, List.of(multipleChoice.getId())
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    void create_shouldThrowBadRequest_whenQuestionIsNotAccessible() {
        stubCreate();
        when(questionService.canAccess(any(), eq(teacher))).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request(List.of(multipleChoice.getId())))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    void create_shouldThrowBadRequest_whenQuestionIsDeleted() {
        multipleChoice.setDeletedAt(LocalDateTime.now());
        stubCreate();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request(List.of(multipleChoice.getId())))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void create_shouldThrowBadRequest_whenQuestionsAreRepeated() {
        when(authUserService.get()).thenReturn(teacher);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request(List.of(multipleChoice.getId(), multipleChoice.getId())))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(questionRepository);
    }

    // ---------- update ----------

    @Test
    void update_shouldRejectQuestionChange_whenAssignmentAlreadyOpened() {
        QuestionAssignment assignment = openedAssignment();
        when(authUserService.get()).thenReturn(teacher);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);

        QuestionAssignmentRequestDTO dto = new QuestionAssignmentRequestDTO(
                null, "Lista 1", null, assignment.getAvailableFrom(), assignment.getAvailableUntil(),
                assignment.getCorrectionMode(), null, List.of(openQuestion.getId())
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.update(assignment.getId(), dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    void update_shouldChangeTitleAndDeadline_whenAssignmentAlreadyOpened() {
        QuestionAssignment assignment = openedAssignment();
        when(authUserService.get()).thenReturn(teacher);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);
        when(assignmentRepository.save(assignment)).thenReturn(assignment);
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId())).thenReturn(assignment.getItems());

        LocalDateTime newDeadline = assignment.getAvailableUntil().plusDays(3);
        QuestionAssignmentRequestDTO dto = new QuestionAssignmentRequestDTO(
                null, "Lista revisada", "Nova descrição", assignment.getAvailableFrom(), newDeadline,
                assignment.getCorrectionMode(), new BigDecimal("10"), List.of(multipleChoice.getId())
        );

        service.update(assignment.getId(), dto);

        assertEquals("Lista revisada", assignment.getTitle());
        assertEquals(newDeadline, assignment.getAvailableUntil());
        assertEquals(1, assignment.getItems().size(), "as questões não podem ser recriadas");
    }

    @Test
    void update_shouldRemoveDeadline_whenAssignmentAlreadyOpened() {
        QuestionAssignment assignment = openedAssignment();
        when(authUserService.get()).thenReturn(teacher);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);
        when(assignmentRepository.save(assignment)).thenReturn(assignment);
        when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId())).thenReturn(assignment.getItems());

        QuestionAssignmentRequestDTO dto = new QuestionAssignmentRequestDTO(
                null, assignment.getTitle(), null, assignment.getAvailableFrom(), null,
                assignment.getCorrectionMode(), new BigDecimal("10"), List.of(multipleChoice.getId())
        );

        service.update(assignment.getId(), dto);

        assertNull(assignment.getAvailableUntil());
    }

    @Test
    void update_shouldKeepSnapshot_whenScheduledListHasQuestionDeletedFromBank() {
        QuestionAssignment assignment = scheduledAssignmentWithDeletedQuestion();
        stubScheduledUpdate(assignment);

        service.update(assignment.getId(), new QuestionAssignmentRequestDTO(
                null, "Lista revisada", null, assignment.getAvailableFrom(), null,
                AssignmentCorrectionMode.AT_END, null, List.of(multipleChoice.getId(), openQuestion.getId())
        ));

        assertEquals("Lista revisada", assignment.getTitle());
        assertEquals(2, assignment.getItems().size());

        QuestionAssignmentItem kept = assignment.getItems().get(0);
        assertEquals(multipleChoice, kept.getSourceQuestion());
        assertEquals("Snapshot da questão excluída", kept.getBody(), "a cópia anterior é mantida");
        assertEquals(1, kept.getItemOrder());
        assertEquals(List.of("goed", "went"), kept.getAlternatives().stream()
                .map(QuestionAssignmentItemAlternative::getAlternativeText).toList());
        assertEquals(2, assignment.getItems().get(1).getItemOrder());
    }

    @Test
    void update_shouldRejectDeletedQuestion_whenItWasNotInTheList() {
        QuestionAssignment assignment = scheduledAssignmentWithDeletedQuestion();
        assignment.getItems().clear();
        stubScheduledUpdate(assignment);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.update(
                assignment.getId(),
                new QuestionAssignmentRequestDTO(
                        null, "Lista 1", null, assignment.getAvailableFrom(), null,
                        AssignmentCorrectionMode.AT_END, null, List.of(multipleChoice.getId())
                )
        ));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    // ---------- delete ----------

    @Test
    void delete_shouldThrowBadRequest_whenAssignmentAlreadyOpened() {
        QuestionAssignment assignment = openedAssignment();
        when(authUserService.getId()).thenReturn(teacher.getId());
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete(assignment.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertNull(assignment.getDeletedAt());
    }

    @Test
    void delete_shouldSoftDelete_whenAssignmentIsScheduled() {
        QuestionAssignment assignment = openedAssignment();
        assignment.setAvailableFrom(LocalDateTime.now().plusDays(1));
        assignment.setAvailableUntil(LocalDateTime.now().plusDays(2));
        when(authUserService.getId()).thenReturn(teacher.getId());
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);

        service.delete(assignment.getId());

        assertNotNull(assignment.getDeletedAt());
    }

    // ---------- findByCourseClass ----------

    @Test
    void findByCourseClass_shouldThrowNotFound_whenUserIsNeitherManagerNorEnrolled() {
        UUID outsiderId = UUID.randomUUID();
        when(authUserService.getId()).thenReturn(outsiderId);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(accessService.canManage(courseClass, outsiderId)).thenReturn(false);
        when(accessService.isEnrolledStudent(courseClass, outsiderId)).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.findByCourseClass(courseClass.getId())
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(assignmentRepository);
    }

    // ---------- helpers ----------

    private void stubCreate() {
        when(authUserService.get()).thenReturn(teacher);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);
        when(questionRepository.findAllById(any())).thenReturn(List.of(multipleChoice, openQuestion));
        when(alternativesRepository.findAllByQuestion_IdIn(any())).thenReturn(alternatives);
    }

    private QuestionAssignmentRequestDTO request(List<UUID> questionIds) {
        LocalDateTime from = LocalDateTime.now().plusDays(1);
        return new QuestionAssignmentRequestDTO(
                courseClass.getId(), "Lista 1", "Revisão", from, from.plusDays(7),
                AssignmentCorrectionMode.AT_END, new BigDecimal("10"), questionIds
        );
    }

    // Lista agendada cuja questão de múltipla escolha foi excluída do banco depois de entrar nela
    private QuestionAssignment scheduledAssignmentWithDeletedQuestion() {
        multipleChoice.setDeletedAt(LocalDateTime.now());

        QuestionAssignment assignment = openedAssignment();
        assignment.setAvailableFrom(LocalDateTime.now().plusDays(1));
        assignment.setAvailableUntil(null);

        QuestionAssignmentItem item = assignment.getItems().get(0);
        item.setBody("Snapshot da questão excluída");
        item.getAlternatives().add(QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(item).altOrder(1).alternativeText("goed").isCorrect(false).build());
        item.getAlternatives().add(QuestionAssignmentItemAlternative.builder()
                .id(UUID.randomUUID()).item(item).altOrder(2).alternativeText("went").isCorrect(true).build());

        return assignment;
    }

    private void stubScheduledUpdate(QuestionAssignment assignment) {
        when(authUserService.get()).thenReturn(teacher);
        when(assignmentRepository.findActiveById(assignment.getId())).thenReturn(Optional.of(assignment));
        when(accessService.canManage(courseClass, teacher.getId())).thenReturn(true);
        lenient().when(questionService.canAccess(any(), eq(teacher))).thenReturn(true);
        lenient().when(questionRepository.findAllById(any())).thenReturn(List.of(multipleChoice, openQuestion));
        lenient().when(alternativesRepository.findAllByQuestion_IdIn(any())).thenReturn(alternatives);
        lenient().when(assignmentRepository.save(assignment)).thenReturn(assignment);
        lenient().when(itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId()))
                .thenAnswer(invocation -> assignment.getItems());
    }

    private QuestionAssignment openedAssignment() {
        QuestionAssignment assignment = QuestionAssignment.builder()
                .id(UUID.randomUUID())
                .courseClass(courseClass)
                .company(courseClass.getCompany())
                .author(teacher)
                .title("Lista 1")
                .availableFrom(LocalDateTime.now().minusHours(1))
                .availableUntil(LocalDateTime.now().plusDays(1))
                .correctionMode(AssignmentCorrectionMode.IMMEDIATE)
                .maxScore(new BigDecimal("10.00"))
                .build();

        assignment.getItems().add(QuestionAssignmentItem.builder()
                .id(UUID.randomUUID())
                .assignment(assignment)
                .sourceQuestion(multipleChoice)
                .itemOrder(1)
                .questionType(QuestionType.MULTIPLE_CHOICE)
                .build());

        return assignment;
    }
}
