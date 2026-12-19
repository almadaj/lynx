package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.TargetAudience;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Getter
@Setter
@ToString(exclude = {"company", "programs"})
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "company_curriculum", schema = "configuracao")
@Builder
public class CompanyCurriculum {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    private Company company;

    @Builder.Default
    @OneToMany(mappedBy = "curriculum", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LanguageProgram> programs = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @Enumerated(EnumType.STRING)
    @CollectionTable(
            name = "company_curriculum_target_audience",
            schema = "configuracao",
            joinColumns = @JoinColumn(name = "curriculum_id")
    )
    @Column(name = "target_audience", nullable = false)
    private Set<TargetAudience> targetAudiences = new HashSet<>();
}
