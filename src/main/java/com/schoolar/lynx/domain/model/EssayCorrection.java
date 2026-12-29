package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Uma tentativa de redação. É gravada no envio, com aiStatus PENDING, e a IA preenche o
 * resultado em segundo plano. Os campos da IA ficam nulos enquanto ela não termina ou se falhar.
 * A revisão do professor fica em teacherReview e só altera score.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "essay_correction", schema = "academico")
public class EssayCorrection {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "base_text_id", nullable = false, updatable = false)
    private EssayBaseText baseText;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", updatable = false)
    private Company company;

    @Column(name = "attempt_number", nullable = false, updatable = false)
    private int attemptNumber;

    @Column(name = "profile_code", length = 50, nullable = false, updatable = false)
    private String profileCode;

    @Column(name = "profile_version", nullable = false, updatable = false)
    private int profileVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Language language;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_language", nullable = false, updatable = false)
    private Language feedbackLanguage;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_level", updatable = false)
    private LanguageLevel targetLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "achieved_level")
    private LanguageLevel achievedLevel;

    @Column(columnDefinition = "TEXT", nullable = false, updatable = false)
    private String text;

    @Column(name = "word_count", nullable = false, updatable = false)
    private int wordCount;

    @Column(name = "ai_score", precision = 5, scale = 2)
    private BigDecimal aiScore;

    @Column(precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "max_score", precision = 5, scale = 2, nullable = false, updatable = false)
    private BigDecimal maxScore;

    @Column(nullable = false)
    private boolean eliminatory;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<EssayCriterionResult> criteria;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<EssayErrorResult> errors;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "revision_suggestions", columnDefinition = "jsonb")
    private List<String> revisionSuggestions;

    @Column(name = "general_feedback", columnDefinition = "TEXT")
    private String generalFeedback;

    @Column(name = "corrected_at")
    private LocalDateTime correctedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_status", length = 20, nullable = false)
    private EssayAiStatus aiStatus;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Último pedido à IA: o envio ou a nova tentativa depois de uma falha. Conta na cota do mês.
    @Column(name = "ai_requested_at", nullable = false)
    private LocalDateTime aiRequestedAt;

    // O aluno marcou "Pedir correção de um professor"; vira REQUESTED quando a IA termina.
    @Column(name = "request_teacher_review", nullable = false)
    private boolean requestTeacherReview;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", length = 20, nullable = false)
    private EssayReviewStatus reviewStatus;

    @Column(name = "review_requested_at")
    private LocalDateTime reviewRequestedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "teacher_review", columnDefinition = "jsonb")
    private EssayTeacherReview teacherReview;
}
