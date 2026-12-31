package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.QuestionAssignmentDetailDTO;
import com.schoolar.lynx.domain.dto.QuestionAssignmentRequestDTO;
import com.schoolar.lynx.domain.dto.QuestionAssignmentSummaryDTO;
import com.schoolar.lynx.domain.mapper.QuestionAssignmentMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.*;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Criação e manutenção das listas pelo professor. O conteúdo das questões é copiado para a lista:
 * o aluno nunca lê o banco de questões, que contém o gabarito.
 */
@Service
@RequiredArgsConstructor
public class QuestionAssignmentService {

    private final QuestionAssignmentRepository assignmentRepository;
    private final QuestionAssignmentItemRepository itemRepository;
    private final QuestionAssignmentAttemptRepository attemptRepository;
    private final QuestionAssignmentAnswerRepository answerRepository;
    private final CourseClassRepository courseClassRepository;
    private final QuestionRepository questionRepository;
    private final QuestionAlternativesRepository alternativesRepository;
    private final QuestionService questionService;
    private final QuestionAssignmentAccessService accessService;
    private final AuthenticatedUserService authUserService;

    @Transactional
    public QuestionAssignmentDetailDTO create(QuestionAssignmentRequestDTO dto) {
        User loggedUser = authUserService.get();

        if (dto.courseClassId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Turma obrigatória");
        }

        CourseClass courseClass = courseClassRepository.findById(dto.courseClassId())
                .filter(course -> accessService.canManage(course, loggedUser.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turma não encontrada"));

        if (!courseClass.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Turma encerrada");
        }

        validatePeriod(dto.availableFrom(), dto.availableUntil());

        QuestionAssignment assignment = QuestionAssignment.builder()
                .courseClass(courseClass)
                .company(courseClass.getCompany())
                .author(loggedUser)
                .title(dto.title().trim())
                .description(dto.description())
                .availableFrom(dto.availableFrom())
                .availableUntil(dto.availableUntil())
                .correctionMode(dto.correctionMode())
                .maxScore(dto.maxScore())
                .build();

        assignment.getItems().addAll(copyQuestions(assignment, dto.questionIds(), loggedUser, Map.of()));

        QuestionAssignment saved = assignmentRepository.save(assignment);

        return QuestionAssignmentMapper.toDetailDTO(saved, saved.getItems());
    }

    /**
     * Antes de abrir, tudo pode mudar. Depois, só título, descrição e prazo: as tentativas já usam as questões.
     */
    @Transactional
    public QuestionAssignmentDetailDTO update(UUID id, QuestionAssignmentRequestDTO dto) {
        User loggedUser = authUserService.get();
        QuestionAssignment assignment = findManageable(id, loggedUser.getId());

        if (assignment.hasStarted()) {
            updateStarted(assignment, dto);
        } else {
            validatePeriod(dto.availableFrom(), dto.availableUntil());

            assignment.setAvailableFrom(dto.availableFrom());
            assignment.setAvailableUntil(dto.availableUntil());
            assignment.setCorrectionMode(dto.correctionMode());
            assignment.setMaxScore(dto.maxScore());

            // Questão excluída do banco depois de entrar na lista mantém a cópia já feita; não pode ser copiada de novo.
            Map<UUID, QuestionAssignmentItem> retained = retainDeletedQuestions(assignment);

            // Remove antes de inserir: o Hibernate executa inserts antes de deletes e violaria (assignment_id, item_order).
            assignment.getItems().clear();
            assignmentRepository.flush();
            assignment.getItems().addAll(copyQuestions(assignment, dto.questionIds(), loggedUser, retained));
        }

        assignment.setTitle(dto.title().trim());
        assignment.setDescription(dto.description());

        QuestionAssignment saved = assignmentRepository.save(assignment);

        return QuestionAssignmentMapper.toDetailDTO(
                saved,
                itemRepository.findAllWithAlternativesByAssignmentId(saved.getId())
        );
    }

    // Só antes de abrir: depois disso já pode haver tentativas.
    @Transactional
    public void delete(UUID id) {
        QuestionAssignment assignment = findManageable(id, authUserService.getId());

        if (assignment.hasStarted()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível excluir uma lista que já foi aberta"
            );
        }

        assignment.setDeletedAt(LocalDateTime.now());
    }

    /**
     * Usado na exclusão da turma, que já validou a permissão: remove respostas, tentativas e listas,
     * nessa ordem, por causa das FKs sem cascade.
     */
    @Transactional
    public void deleteAllByCourseClass(UUID courseClassId) {
        answerRepository.deleteAllByCourseClassId(courseClassId);
        attemptRepository.deleteAllByCourseClassId(courseClassId);
        assignmentRepository.deleteAllByCourseClassId(courseClassId);
    }

    @Transactional(readOnly = true)
    public QuestionAssignmentDetailDTO findById(UUID id) {
        QuestionAssignment assignment = findManageable(id, authUserService.getId());

        return QuestionAssignmentMapper.toDetailDTO(
                assignment,
                itemRepository.findAllWithAlternativesByAssignmentId(id)
        );
    }

    /**
     * Professor da turma e HEADTEACHER+ veem todas as listas; o aluno matriculado vê as já abertas, com a sua tentativa.
     */
    @Transactional(readOnly = true)
    public List<QuestionAssignmentSummaryDTO> findByCourseClass(UUID courseClassId) {
        UUID userId = authUserService.getId();

        CourseClass courseClass = courseClassRepository.findById(courseClassId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turma não encontrada"));

        if (accessService.canManage(courseClass, userId)) {
            List<QuestionAssignment> assignments = assignmentRepository.findActiveByCourseClassId(courseClassId);
            Map<UUID, Long> itemCounts = countItems(assignments);

            return assignments.stream()
                    .map(assignment -> QuestionAssignmentMapper.toSummaryDTO(
                            assignment,
                            itemCounts.getOrDefault(assignment.getId(), 0L).intValue(),
                            null
                    ))
                    .toList();
        }

        if (!accessService.isEnrolledStudent(courseClass, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Turma não encontrada");
        }

        List<QuestionAssignment> assignments =
                assignmentRepository.findStartedByCourseClassId(courseClassId, LocalDateTime.now());
        Map<UUID, Long> itemCounts = countItems(assignments);
        Map<UUID, QuestionAssignmentAttempt> attempts = assignments.isEmpty()
                ? Map.of()
                : attemptRepository.findAllByStudentIdAndAssignmentIdIn(
                                userId,
                                assignments.stream().map(QuestionAssignment::getId).toList()
                        )
                        .stream()
                        .collect(Collectors.toMap(attempt -> attempt.getAssignment().getId(), Function.identity()));

        return assignments.stream()
                .map(assignment -> QuestionAssignmentMapper.toSummaryDTO(
                        assignment,
                        itemCounts.getOrDefault(assignment.getId(), 0L).intValue(),
                        attempts.get(assignment.getId())
                ))
                .toList();
    }

    public QuestionAssignment findManageable(UUID id, UUID userId) {
        return assignmentRepository.findActiveById(id)
                .filter(assignment -> accessService.canManage(assignment.getCourseClass(), userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lista não encontrada"));
    }

    private void updateStarted(QuestionAssignment assignment, QuestionAssignmentRequestDTO dto) {
        List<UUID> currentQuestionIds = assignment.getItems().stream()
                .map(item -> item.getSourceQuestion().getId())
                .toList();

        boolean lockedFieldsChanged =
                !assignment.getAvailableFrom().equals(dto.availableFrom())
                        || assignment.getCorrectionMode() != dto.correctionMode()
                        || !Objects.equals(scaled(assignment.getMaxScore()), scaled(dto.maxScore()))
                        || !currentQuestionIds.equals(dto.questionIds());

        if (lockedFieldsChanged) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Depois que a lista abre, só é possível alterar título, descrição e prazo"
            );
        }

        if (dto.availableUntil() != null && !dto.availableUntil().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O prazo deve ser uma data futura");
        }

        validatePeriod(assignment.getAvailableFrom(), dto.availableUntil());
        assignment.setAvailableUntil(dto.availableUntil());
    }

    /**
     * Copia enunciado, gabarito e alternativas de cada questão na ordem recebida.
     * O professor só pode usar questões que consegue ver no banco e que não foram excluídas;
     * a exceção são as já presentes na lista (retained), que reaproveitam a cópia anterior.
     */
    private List<QuestionAssignmentItem> copyQuestions(
            QuestionAssignment assignment,
            List<UUID> questionIds,
            User loggedUser,
            Map<UUID, QuestionAssignmentItem> retained
    ) {
        if (new HashSet<>(questionIds).size() != questionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A lista possui questões repetidas");
        }

        Map<UUID, Question> questions = questionRepository.findAllById(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));

        Map<UUID, List<QuestionAlternatives>> alternativesByQuestion = alternativesRepository
                .findAllByQuestion_IdIn(questionIds)
                .stream()
                .collect(Collectors.groupingBy(alternative -> alternative.getQuestion().getId()));

        List<QuestionAssignmentItem> items = new ArrayList<>();
        int order = 1;

        for (UUID questionId : questionIds) {
            QuestionAssignmentItem retainedItem = retained.get(questionId);

            if (retainedItem != null) {
                retainedItem.setItemOrder(order++);
                items.add(retainedItem);
                continue;
            }

            Question question = questions.get(questionId);

            if (question == null
                    || question.getDeletedAt() != null
                    || !questionService.canAccess(question, loggedUser)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Questão não encontrada: " + questionId);
            }

            QuestionAssignmentItem item = QuestionAssignmentItem.builder()
                    .assignment(assignment)
                    .sourceQuestion(question)
                    .itemOrder(order++)
                    .questionType(question.getQuestionType())
                    .header(question.getHeader())
                    .body(question.getBody())
                    .footer(question.getFooter())
                    .expectedAnswer(question.getExpectedAnswer())
                    .build();

            if (item.isMultipleChoice()) {
                item.getAlternatives().addAll(copyAlternatives(
                        item,
                        alternativesByQuestion.getOrDefault(questionId, List.of())
                ));
            }

            items.add(item);
        }

        return items;
    }

    /**
     * Duplica os itens cuja questão de origem foi excluída do banco, antes de a lista ser limpa.
     * Chave: id da questão de origem. A ordem é definida depois, conforme o pedido.
     */
    private Map<UUID, QuestionAssignmentItem> retainDeletedQuestions(QuestionAssignment assignment) {
        return assignment.getItems().stream()
                .filter(item -> item.getSourceQuestion().getDeletedAt() != null)
                .collect(Collectors.toMap(
                        item -> item.getSourceQuestion().getId(),
                        item -> duplicateItem(assignment, item)
                ));
    }

    private QuestionAssignmentItem duplicateItem(QuestionAssignment assignment, QuestionAssignmentItem source) {
        QuestionAssignmentItem copy = QuestionAssignmentItem.builder()
                .assignment(assignment)
                .sourceQuestion(source.getSourceQuestion())
                .questionType(source.getQuestionType())
                .header(source.getHeader())
                .body(source.getBody())
                .footer(source.getFooter())
                .expectedAnswer(source.getExpectedAnswer())
                .build();

        source.getAlternatives().forEach(alternative -> copy.getAlternatives().add(
                QuestionAssignmentItemAlternative.builder()
                        .item(copy)
                        .altOrder(alternative.getAltOrder())
                        .alternativeText(alternative.getAlternativeText())
                        .isCorrect(alternative.isCorrect())
                        .build()
        ));

        return copy;
    }

    private List<QuestionAssignmentItemAlternative> copyAlternatives(
            QuestionAssignmentItem item,
            List<QuestionAlternatives> alternatives
    ) {
        long correctCount = alternatives.stream().filter(QuestionAlternatives::isCorrect).count();

        if (alternatives.size() < 2 || correctCount != 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Questão de múltipla escolha sem alternativas válidas: " + item.getSourceQuestion().getId()
            );
        }

        return alternatives.stream()
                .sorted(Comparator.comparingInt(QuestionAlternatives::getAltOrder))
                .map(alternative -> QuestionAssignmentItemAlternative.builder()
                        .item(item)
                        .altOrder(alternative.getAltOrder())
                        .alternativeText(alternative.getAlternativeText())
                        .isCorrect(alternative.isCorrect())
                        .build())
                .toList();
    }

    private Map<UUID, Long> countItems(List<QuestionAssignment> assignments) {
        if (assignments.isEmpty()) {
            return Map.of();
        }

        return itemRepository.countByAssignmentIds(assignments.stream().map(QuestionAssignment::getId).toList())
                .stream()
                .collect(Collectors.toMap(
                        QuestionAssignmentItemRepository.ItemCount::getAssignmentId,
                        QuestionAssignmentItemRepository.ItemCount::getTotal
                ));
    }

    // Sem prazo a lista fica aberta até o fim da turma.
    private void validatePeriod(LocalDateTime availableFrom, LocalDateTime availableUntil) {
        if (availableUntil != null && !availableUntil.isAfter(availableFrom)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O prazo deve ser posterior à data de abertura"
            );
        }
    }

    private static BigDecimal scaled(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : null;
    }
}
