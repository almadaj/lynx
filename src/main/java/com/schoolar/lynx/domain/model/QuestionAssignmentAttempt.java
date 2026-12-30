package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.AssignmentAttemptStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;

/**
 * Tentativa única do aluno em uma lista. score só é preenchido quando todas as respostas estão corrigidas.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "question_assignment_attempt", schema = "academico")
public class QuestionAssignmentAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id", nullable = false, updatable = false)
    private QuestionAssignment assignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private User student;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private AssignmentAttemptStatus status;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "correct_count", nullable = false)
    private int correctCount;

    @Column(name = "total_count", nullable = false, updatable = false)
    private int totalCount;

    @Column(precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "general_comment", columnDefinition = "TEXT")
    private String generalComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Recalcula acertos, status e nota a partir das respostas de uma tentativa já enviada.
     * Questão sem resposta conta como erro. A nota só existe quando não há resposta aguardando correção.
     */
    public void applyCorrection(Collection<QuestionAssignmentAnswer> answers, BigDecimal maxScore) {
        correctCount = (int) answers.stream()
                .filter(answer -> Boolean.TRUE.equals(answer.getIsCorrect()))
                .count();

        boolean pendingReview = answers.stream()
                .map(QuestionAssignmentAnswer::getIsCorrect)
                .anyMatch(Objects::isNull);

        status = pendingReview ? AssignmentAttemptStatus.SUBMITTED : AssignmentAttemptStatus.GRADED;

        score = !pendingReview && maxScore != null && totalCount > 0
                ? maxScore.multiply(BigDecimal.valueOf(correctCount))
                        .divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP)
                : null;
    }
}
