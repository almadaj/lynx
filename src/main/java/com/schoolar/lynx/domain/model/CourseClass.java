package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "course_class", schema = "academico")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@ToString
@EqualsAndHashCode
@Builder
public class CourseClass {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LanguageLevel level;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Language language;

    @Min(1)
    @Max(100)
    @Column(nullable = false)
    private Integer maxStudents;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private User teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false)
    private LocalDateTime startDate;

    private LocalDateTime endDate;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "courseClass",
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<CourseClassStudent> students = new ArrayList<>();

    @OneToMany(mappedBy = "courseClass",
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<CourseClassSchedule> schedules = new ArrayList<>();

    // Ativa: sem data de término ou com término ainda não alcançado (mesma regra das consultas do repositório).
    public boolean isActive() {
        return endDate == null || !endDate.isBefore(LocalDateTime.now());
    }

    // Turma encerrada só pode ser alterada (dados ou alunos) pela direção.
    public Role requiredRoleToManage() {
        return isActive() ? Role.HEADTEACHER : Role.PRINCIPAL;
    }
}
