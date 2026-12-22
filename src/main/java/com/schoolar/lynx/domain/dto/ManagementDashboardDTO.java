package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LearningGoal;
import com.schoolar.lynx.domain.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;

// Dashboard compartilhado por HEADTEACHER, PRINCIPAL e ADMIN; role indica qual deles recebeu.
@Getter
@Builder
@AllArgsConstructor
public final class ManagementDashboardDTO implements DashboardDTO {
    private final Role role;

    private final long totalClasses;
    private final long activeClasses;
    private final long activeClassesWithoutTeacher;

    private final long totalStudents;
    private final long activeTeachers;
    private final long studentsWithoutClass;

    // Percentual (0-100) de vagas ocupadas nas turmas ativas; null quando não há vagas.
    private final Double occupancyRate;

    // Todos os níveis presentes, em ordem, com zero quando não houver ocorrências.
    private final Map<LanguageLevel, Long> activeClassesByLevel;
    private final Map<LanguageLevel, Long> studentsByCurrentLevel;

    private final long studentsWithLearningProfile;
    // Objetivos de aprendizagem dos alunos; todos presentes, em ordem, com zero quando não houver ocorrências.
    private final Map<LearningGoal, Long> learningGoals;
}
