package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Getter
@Setter
@ToString(exclude = "curriculum")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "language_program",
        schema = "configuracao",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_language_program_curriculum_language",
                columnNames = {"curriculum_id", "language"}
        )
)
@Builder
public class LanguageProgram {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curriculum_id", nullable = false)
    private CompanyCurriculum curriculum;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Language language;

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "language_program_level",
            schema = "configuracao",
            joinColumns = @JoinColumn(name = "language_program_id")
    )
    @Column(name = "level", nullable = false)
    private Set<LanguageLevel> levels = new HashSet<>();

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "language_program_certification",
            schema = "configuracao",
            joinColumns = @JoinColumn(name = "language_program_id")
    )
    @Column(name = "certification", nullable = false)
    private Set<Certification> certifications = new HashSet<>();
}
