package com.schoolar.lynx.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "question_assignment_item_alternative", schema = "academico")
public class QuestionAssignmentItemAlternative {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private QuestionAssignmentItem item;

    @Column(name = "alt_order", nullable = false)
    private int altOrder;

    @Column(name = "alternative_text", columnDefinition = "TEXT", nullable = false)
    private String alternativeText;

    @Column(name = "is_correct", nullable = false)
    private boolean isCorrect;
}
