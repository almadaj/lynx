package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;

@Getter
@Builder
@AllArgsConstructor
public final class TeacherDashboardDTO implements DashboardDTO {
    private final long totalClasses;
    private final long activeClasses;

    // Alunos distintos nas turmas ativas do professor.
    private final long totalStudents;

    // Questões do professor nesta instituição, em qualquer privacidade.
    private final long ownQuestions;
    // Questões institucionais (privacy = 1) de outros autores desta instituição.
    private final long institutionQuestions;
    private final long totalQuestions;

    // Todos os níveis presentes, em ordem, com zero quando não houver ocorrências.
    private final Map<LanguageLevel, Long> studentsByCurrentLevel;

    // Apenas certificações com interesse entre os alunos do professor, da mais para a menos procurada.
    private final Map<Certification, Long> certificationInterests;

    @Override
    public Role getRole() {
        return Role.TEACHER;
    }
}
