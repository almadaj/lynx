package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.StudentsToCourseClassDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseClassStudentsService {
    private final CourseClassStudentRepository repository;
    private final CourseClassRepository courseClassRepository;
    private final UserRepository userRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final CompanyAuthorizationService authorizationService;

    @Transactional
    public void addStudent(UUID classId, StudentsToCourseClassDTO dto) {
        addStudents(classId, List.of(dto.getUserId()));
    }

    /**
     * Matrícula em lote, tudo ou nada: se algum aluno for inválido, nenhum é matriculado.
     */
    @Transactional
    public void addStudents(UUID classId, List<UUID> userIds) {
        CourseClass courseClass = findCourseClass(classId, "Turma não encontrada");
        UUID companyId = courseClass.getCompany().getId();

        authorizationService.require(Role.HEADTEACHER, companyId);
        requireActive(courseClass, "Turma está desativada");

        List<UUID> studentIds = userIds.stream().distinct().toList();

        Set<UUID> companyStudents = new HashSet<>(
                userCompanyRepository.findActiveMemberIdsByRole(companyId, Role.STUDENT, studentIds)
        );
        List<UUID> notStudents = studentIds.stream()
                .filter(id -> !companyStudents.contains(id))
                .toList();

        if (!notStudents.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Usuários não são alunos ativos desta instituição: " + notStudents
            );
        }

        List<UUID> alreadyEnrolled = repository.findEnrolledStudentIds(classId, studentIds);

        if (!alreadyEnrolled.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Aluno já cadastrado nessa turma: " + alreadyEnrolled
            );
        }

        if (repository.countByCourseClassId(classId) + studentIds.size() > courseClass.getMaxStudents()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Turma já atingiu o limite de alunos"
            );
        }

        LocalDateTime now = LocalDateTime.now();
        List<CourseClassStudent> enrollments = studentIds.stream()
                .map(studentId -> {
                    CourseClassStudent enrollment = new CourseClassStudent();
                    enrollment.setCourseClass(courseClass);
                    enrollment.setStudent(userRepository.getReferenceById(studentId));
                    enrollment.setEnrollmentDate(now);
                    return enrollment;
                })
                .toList();

        repository.saveAll(enrollments);
    }

    @Transactional
    public void removeStudent(UUID classId, UUID studentId) {
        CourseClass courseClass = findCourseClass(classId, "Turma não encontrada");

        authorizationService.require(Role.HEADTEACHER, courseClass.getCompany().getId());

        CourseClassStudent enrollment = repository
                .findByCourseClassIdAndStudentId(classId, studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Aluno não está matriculado nesta turma"
                ));

        repository.delete(enrollment);
    }

    @Transactional
    public void transferStudent(UUID classId, UUID studentId, UUID newClassId){
        CourseClass courseClass = findCourseClass(classId, "Turma não encontrada");

        authorizationService.require(Role.HEADTEACHER, courseClass.getCompany().getId());

        CourseClass newCourseClass = findCourseClass(newClassId, "Turma destino não encontrada");

        if (!newCourseClass.getCompany().getId().equals(courseClass.getCompany().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Turma destino pertence a outra instituição"
            );
        }

        CourseClassStudent enrollment = repository
                .findByCourseClassIdAndStudentId(classId, studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Aluno não está matriculado nesta turma"
                ));

        if (repository.existsByCourseClassIdAndStudentId(newClassId, studentId)){
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Aluno já está matriculado na turma destino"
            );
        }

        if (repository.countByCourseClassId(newClassId) >= newCourseClass.getMaxStudents()){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Turma destino atingiu o limite de alunos"
            );
        }

        requireActive(courseClass, "Turma está desativada");
        requireActive(newCourseClass, "Turma destino está desativada");

        enrollment.setCourseClass(newCourseClass);
        repository.save(enrollment);
    }

    private CourseClass findCourseClass(UUID classId, String notFoundMessage) {
        return courseClassRepository.findById(classId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        notFoundMessage
                ));
    }

    private void requireActive(CourseClass courseClass, String message) {
        if (courseClass.getEndDate() != null &&
                courseClass.getEndDate().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }
}
