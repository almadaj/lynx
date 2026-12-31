package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.AssignmentCorrectionMode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lista de questões indicada pelo professor para uma turma.
 * As questões são cópias (itens) feitas na criação, para que edições no banco não alterem a lista.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "question_assignment", schema = "academico")
public class QuestionAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_class_id", nullable = false, updatable = false)
    private CourseClass courseClass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false, updatable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(length = 150, nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "available_from", nullable = false)
    private LocalDateTime availableFrom;

    // Nulo: sem prazo próprio, a lista encerra junto com a turma.
    @Column(name = "available_until")
    private LocalDateTime availableUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "correction_mode", length = 20, nullable = false)
    private AssignmentCorrectionMode correctionMode;

    @Column(name = "max_score", precision = 5, scale = 2)
    private BigDecimal maxScore;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToMany(mappedBy = "assignment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("itemOrder ASC")
    @Builder.Default
    private List<QuestionAssignmentItem> items = new ArrayList<>();

    // Aberta para o aluno: já começou e ainda não terminou.
    public boolean isOpen() {
        return hasStarted() && !isClosed();
    }

    public boolean hasStarted() {
        return !availableFrom.isAfter(LocalDateTime.now());
    }

    public boolean isClosed() {
        LocalDateTime deadline = effectiveDeadline();
        return deadline != null && !deadline.isAfter(LocalDateTime.now());
    }

    /**
     * Prazo próprio da lista ou, sem ele, o término da turma. Nulo: a lista não encerra.
     */
    public LocalDateTime effectiveDeadline() {
        return availableUntil != null ? availableUntil : courseClass.getEndDate();
    }
}
