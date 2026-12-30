package com.schoolar.lynx.controller;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.service.QuestionAssignmentAttemptService;
import com.schoolar.lynx.service.QuestionAssignmentReviewService;
import com.schoolar.lynx.service.QuestionAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/assignment")
public class QuestionAssignmentController {

    private final QuestionAssignmentService assignmentService;
    private final QuestionAssignmentAttemptService attemptService;
    private final QuestionAssignmentReviewService reviewService;

    @PostMapping
    public ResponseEntity<QuestionAssignmentDetailDTO> create(@Valid @RequestBody QuestionAssignmentRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<QuestionAssignmentDetailDTO> update(
            @PathVariable UUID id,
            @Valid @RequestBody QuestionAssignmentRequestDTO dto
    ) {
        return ResponseEntity.ok(assignmentService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        assignmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // O recorte por papel (professor vê todas, aluno vê as abertas com a sua tentativa) é feito no backend
    @GetMapping("/course/{courseClassId}")
    public ResponseEntity<List<QuestionAssignmentSummaryDTO>> findByCourseClass(@PathVariable UUID courseClassId) {
        return ResponseEntity.ok(assignmentService.findByCourseClass(courseClassId));
    }

    // Visão do professor, com gabarito
    @GetMapping("/{id}")
    public ResponseEntity<QuestionAssignmentDetailDTO> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(assignmentService.findById(id));
    }

    @GetMapping("/{id}/attempts")
    public ResponseEntity<List<AssignmentAttemptSummaryDTO>> findAttempts(@PathVariable UUID id) {
        return ResponseEntity.ok(reviewService.findAttempts(id));
    }

    @PostMapping("/{id}/attempt")
    public ResponseEntity<AssignmentAttemptDTO> start(@PathVariable UUID id) {
        return ResponseEntity.ok(attemptService.start(id));
    }

    @GetMapping("/{id}/attempt/me")
    public ResponseEntity<AssignmentAttemptDTO> findMyAttempt(@PathVariable UUID id) {
        return ResponseEntity.ok(attemptService.findMine(id));
    }

    @GetMapping("/attempt/{attemptId}")
    public ResponseEntity<AssignmentAttemptDTO> findAttempt(@PathVariable UUID attemptId) {
        return ResponseEntity.ok(reviewService.findAttempt(attemptId));
    }

    @PutMapping("/attempt/{attemptId}/answer/{itemId}")
    public ResponseEntity<AssignmentAttemptDTO> saveAnswer(
            @PathVariable UUID attemptId,
            @PathVariable UUID itemId,
            @Valid @RequestBody AssignmentAnswerRequestDTO dto
    ) {
        return ResponseEntity.ok(attemptService.saveAnswer(attemptId, itemId, dto));
    }

    @PostMapping("/attempt/{attemptId}/submit")
    public ResponseEntity<AssignmentAttemptDTO> submit(@PathVariable UUID attemptId) {
        return ResponseEntity.ok(attemptService.submit(attemptId));
    }

    @PutMapping("/attempt/{attemptId}/review")
    public ResponseEntity<AssignmentAttemptDTO> review(
            @PathVariable UUID attemptId,
            @Valid @RequestBody AssignmentReviewRequestDTO dto
    ) {
        return ResponseEntity.ok(reviewService.review(attemptId, dto));
    }
}
