package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LanguageSkill;
import com.schoolar.lynx.domain.enums.LearningGoal;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Getter
@Setter
@ToString(exclude = "user")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "learning_profile", schema = "academico")
@Builder
public class LearningProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Language language;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_level", nullable = false)
    private LanguageLevel currentLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_level", nullable = false)
    private LanguageLevel targetLevel;

    // Preenchido apenas pelo sistema (futuro teste de nível); nunca exposto ao usuário.
    @Enumerated(EnumType.STRING)
    @Column(name = "assessed_level")
    private LanguageLevel assessedLevel;

    @Column(name = "goal_title", length = 150)
    private String goalTitle;

    @Column(name = "goal_date")
    private LocalDate goalDate;

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "learning_profile_goal",
            schema = "academico",
            joinColumns = @JoinColumn(name = "learning_profile_id")
    )
    @Column(name = "goal", nullable = false)
    private Set<LearningGoal> goals = new HashSet<>();

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "learning_profile_skill",
            schema = "academico",
            joinColumns = @JoinColumn(name = "learning_profile_id")
    )
    @Column(name = "skill", nullable = false)
    private Set<LanguageSkill> prioritySkills = new HashSet<>();

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "learning_profile_certification",
            schema = "academico",
            joinColumns = @JoinColumn(name = "learning_profile_id")
    )
    @Column(name = "certification", nullable = false)
    private Set<Certification> certificationInterests = new HashSet<>();
}
