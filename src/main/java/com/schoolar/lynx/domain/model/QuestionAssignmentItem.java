package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.QuestionType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cópia de uma questão do banco dentro da lista. Contém o gabarito: nunca vai para o aluno sem o filtro do mapper.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "question_assignment_item", schema = "academico")
public class QuestionAssignmentItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id", nullable = false, updatable = false)
    private QuestionAssignment assignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_question_id", nullable = false, updatable = false)
    private Question sourceQuestion;

    @Column(name = "item_order", nullable = false)
    private int itemOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", length = 30, nullable = false)
    private QuestionType questionType;

    @Column(columnDefinition = "TEXT")
    private String header;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(columnDefinition = "TEXT")
    private String footer;

    @Column(name = "expected_answer", columnDefinition = "TEXT")
    private String expectedAnswer;

    @OneToMany(mappedBy = "item", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("altOrder ASC")
    @Builder.Default
    private List<QuestionAssignmentItemAlternative> alternatives = new ArrayList<>();

    public boolean isMultipleChoice() {
        return questionType == QuestionType.MULTIPLE_CHOICE;
    }
}
