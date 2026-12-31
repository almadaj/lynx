package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.AssignmentAnswerRequestDTO;
import com.schoolar.lynx.domain.dto.AssignmentAttemptDTO;
import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import com.schoolar.lynx.domain.mapper.QuestionAssignmentMapper;
import com.schoolar.lynx.domain.model.*;
import com.schoolar.lynx.repository.QuestionAssignmentAnswerRepository;
import com.schoolar.lynx.repository.QuestionAssignmentAttemptRepository;
import com.schoolar.lynx.repository.QuestionAssignmentItemRepository;
import com.schoolar.lynx.repository.QuestionAssignmentRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Fluxo do aluno: iniciar a tentativa única, responder e enviar.
 * Não há agendamento: tentativa em andamento com prazo vencido é finalizada na próxima leitura.
 */
@Service
@RequiredArgsConstructor
public class QuestionAssignmentAttemptService {

    private final QuestionAssignmentRepository assignmentRepository;
    private final QuestionAssignmentItemRepository itemRepository;
    private final QuestionAssignmentAttemptRepository attemptRepository;
    private final QuestionAssignmentAnswerRepository answerRepository;
    private final QuestionAssignmentAccessService accessService;
    private final AuthenticatedUserService authUserService;

    // Idempotente: se o aluno já iniciou, devolve a tentativa existente.
    @Transactional
    public AssignmentAttemptDTO start(UUID assignmentId) {
        User student = authUserService.get();
        QuestionAssignment assignment = findVisibleAssignment(assignmentId, student.getId());

        var existing = attemptRepository.findByAssignmentIdAndStudentId(assignmentId, student.getId());

        if (existing.isPresent()) {
            return loadView(existing.get());
        }

        if (!assignment.isOpen()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O prazo da lista terminou");
        }

        List<QuestionAssignmentItem> items = itemRepository.findAllWithAlternativesByAssignmentId(assignmentId);

        QuestionAssignmentAttempt attempt = QuestionAssignmentAttempt.builder()
                .assignment(assignment)
                .student(student)
                .status(AssignmentAttemptStatus.IN_PROGRESS)
                .startedAt(LocalDateTime.now())
                .correctCount(0)
                .totalCount(items.size())
                .build();

        try {
            attemptRepository.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            // Duas requisições simultâneas: a restrição (assignment_id, student_id) garante a tentativa única.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tentativa já iniciada");
        }

        return QuestionAssignmentMapper.toAttemptDTO(attempt, items, Map.of(), false);
    }

    @Transactional
    public AssignmentAttemptDTO findMine(UUID assignmentId) {
        UUID studentId = authUserService.getId();
        findVisibleAssignment(assignmentId, studentId);

        QuestionAssignmentAttempt attempt = attemptRepository.findByAssignmentIdAndStudentId(assignmentId, studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tentativa não encontrada"));

        return loadView(attempt);
    }

    /**
     * No modo IMMEDIATE a múltipla escolha é corrigida na hora e a resposta fica travada.
     * No modo AT_END a resposta pode ser trocada até o envio.
     */
    @Transactional
    public AssignmentAttemptDTO saveAnswer(UUID attemptId, UUID itemId, AssignmentAnswerRequestDTO dto) {
        QuestionAssignmentAttempt attempt = findOwnAttempt(attemptId);
        QuestionAssignment assignment = attempt.getAssignment();
        List<QuestionAssignmentItem> items = itemRepository.findAllWithAlternativesByAssignmentId(assignment.getId());
        List<QuestionAssignmentAnswer> answers = new ArrayList<>(answerRepository.findAllByAttemptId(attemptId));

        if (finalizeIfExpired(attempt, items, answers)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O prazo da lista terminou");
        }

        if (attempt.getStatus() != AssignmentAttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A lista já foi enviada");
        }

        QuestionAssignmentItem item = items.stream()
                .filter(candidate -> candidate.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Questão não encontrada na lista"));

        boolean immediate = assignment.getCorrectionMode() == AssignmentCorrectionMode.IMMEDIATE;

        QuestionAssignmentAnswer answer = answers.stream()
                .filter(candidate -> candidate.getItem().getId().equals(itemId))
                .findFirst()
                .orElse(null);

        if (answer != null && immediate) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Na correção imediata a resposta não pode ser alterada"
            );
        }

        if (answer == null) {
            answer = QuestionAssignmentAnswer.builder().attempt(attempt).item(item).build();
            answers.add(answer);
        }

        fillAnswer(answer, item, dto, immediate);
        answer.setAnsweredAt(LocalDateTime.now());
        answerRepository.save(answer);

        if (immediate) {
            attempt.setCorrectCount((int) answers.stream()
                    .filter(candidate -> Boolean.TRUE.equals(candidate.getIsCorrect()))
                    .count());
        }

        return toView(attempt, items, answers, false);
    }

    @Transactional
    public AssignmentAttemptDTO submit(UUID attemptId) {
        QuestionAssignmentAttempt attempt = findOwnAttempt(attemptId);

        if (attempt.getStatus() != AssignmentAttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A lista já foi enviada");
        }

        List<QuestionAssignmentItem> items =
                itemRepository.findAllWithAlternativesByAssignmentId(attempt.getAssignment().getId());
        List<QuestionAssignmentAnswer> answers = answerRepository.findAllByAttemptId(attemptId);

        finalizeAttempt(attempt, answers);

        return toView(attempt, items, answers, false);
    }

    /**
     * Finaliza a tentativa em andamento cujo prazo já terminou. Usado também na visão do professor.
     * Os itens devem estar carregados na mesma sessão, para que answer.getItem() não gere consultas.
     *
     * @return true se a tentativa foi finalizada agora.
     */
    public boolean finalizeIfExpired(
            QuestionAssignmentAttempt attempt,
            List<QuestionAssignmentItem> items,
            List<QuestionAssignmentAnswer> answers
    ) {
        if (attempt.getStatus() != AssignmentAttemptStatus.IN_PROGRESS || !attempt.getAssignment().isClosed()) {
            return false;
        }

        finalizeAttempt(attempt, answers);
        return true;
    }

    // Corrige a múltipla escolha; questão aberta fica com isCorrect nulo até o professor corrigir.
    private void finalizeAttempt(QuestionAssignmentAttempt attempt, List<QuestionAssignmentAnswer> answers) {
        QuestionAssignment assignment = attempt.getAssignment();

        for (QuestionAssignmentAnswer answer : answers) {
            if (answer.getItem().isMultipleChoice()) {
                answer.setIsCorrect(answer.getSelectedAlternative() != null
                        && answer.getSelectedAlternative().isCorrect());
            }
        }

        LocalDateTime now = LocalDateTime.now();
        attempt.setSubmittedAt(assignment.isClosed() ? assignment.effectiveDeadline() : now);
        attempt.applyCorrection(answers, assignment.getMaxScore());
    }

    private void fillAnswer(
            QuestionAssignmentAnswer answer,
            QuestionAssignmentItem item,
            AssignmentAnswerRequestDTO dto,
            boolean immediate
    ) {
        if (item.isMultipleChoice()) {
            QuestionAssignmentItemAlternative alternative = item.getAlternatives().stream()
                    .filter(candidate -> candidate.getId().equals(dto.selectedAlternativeId()))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alternativa inválida"));

            answer.setSelectedAlternative(alternative);
            answer.setTextAnswer(null);
            answer.setIsCorrect(immediate ? alternative.isCorrect() : null);
            return;
        }

        if (dto.textAnswer() == null || dto.textAnswer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A resposta não pode ficar em branco");
        }

        answer.setSelectedAlternative(null);
        answer.setTextAnswer(dto.textAnswer().trim());
        answer.setIsCorrect(null);
    }

    private AssignmentAttemptDTO loadView(QuestionAssignmentAttempt attempt) {
        List<QuestionAssignmentItem> items =
                itemRepository.findAllWithAlternativesByAssignmentId(attempt.getAssignment().getId());
        List<QuestionAssignmentAnswer> answers = answerRepository.findAllByAttemptId(attempt.getId());

        finalizeIfExpired(attempt, items, answers);

        return toView(attempt, items, answers, false);
    }

    static AssignmentAttemptDTO toView(
            QuestionAssignmentAttempt attempt,
            List<QuestionAssignmentItem> items,
            List<QuestionAssignmentAnswer> answers,
            boolean reviewerView
    ) {
        Map<UUID, QuestionAssignmentAnswer> answersByItemId = answers.stream()
                .collect(Collectors.toMap(answer -> answer.getItem().getId(), Function.identity()));

        return QuestionAssignmentMapper.toAttemptDTO(attempt, items, answersByItemId, reviewerView);
    }

    // Lista já aberta (ou encerrada) de uma turma em que o aluno está matriculado.
    private QuestionAssignment findVisibleAssignment(UUID assignmentId, UUID studentId) {
        return assignmentRepository.findActiveById(assignmentId)
                .filter(QuestionAssignment::hasStarted)
                .filter(assignment -> accessService.isEnrolledStudent(assignment.getCourseClass(), studentId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lista não encontrada"));
    }

    private QuestionAssignmentAttempt findOwnAttempt(UUID attemptId) {
        UUID studentId = authUserService.getId();

        return attemptRepository.findWithAssignmentById(attemptId)
                .filter(attempt -> attempt.getStudent().getId().equals(studentId))
                .filter(attempt -> accessService.isEnrolledStudent(attempt.getAssignment().getCourseClass(), studentId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tentativa não encontrada"));
    }
}
