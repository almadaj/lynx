package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Quem pode gerenciar e corrigir as listas de uma turma e quem pode respondê-las.
 */
@Service
@RequiredArgsConstructor
public class QuestionAssignmentAccessService {

    private final UserCompanyRepository userCompanyRepository;
    private final CourseClassStudentRepository courseClassStudentRepository;

    // HEADTEACHER+ da instituição ou o professor responsável pela turma.
    public boolean canManage(CourseClass courseClass, UUID userId) {
        Role role = userCompanyRepository
                .findByUserIdAndCompanyIdAndActiveTrue(userId, courseClass.getCompany().getId())
                .map(UserCompany::getRole)
                .orElse(null);

        if (role == null) {
            return false;
        }

        if (role.hasPermission(Role.HEADTEACHER)) {
            return true;
        }

        return role == Role.TEACHER
                && courseClass.getTeacher() != null
                && courseClass.getTeacher().getId().equals(userId);
    }

    // Mesma regra de acesso à turma: aluno matriculado e turma ativa.
    public boolean isEnrolledStudent(CourseClass courseClass, UUID userId) {
        return courseClass.isActive()
                && courseClassStudentRepository.existsByCourseClassIdAndStudentId(courseClass.getId(), userId);
    }
}
