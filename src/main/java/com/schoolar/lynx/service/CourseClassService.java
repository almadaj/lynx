package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.CourseClassMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.notification.messaging.producer.ClassCreatedProducer;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.utils.MapperUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseClassService {
    private final CourseClassRepository courseRepository;
    private final CourseClassStudentRepository courseClassStudentRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final AuthenticatedUserService authenticatedUserService;
    private final CompanyAuthorizationService authorizationService;
    private final UserCompanyService userCompanyService;
    private final ClassCreatedProducer classCreatedProducer;

    public CourseClassResponseDTO create (CourseClassCreateDTO dto){
        CourseClass finalDto = new CourseClass();
        Company company = companyRepository.findById(dto.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Empresa não encontrada"
            ));

        authorizationService.require(Role.HEADTEACHER, company.getId());

        User teacher = userRepository.findById(dto.getTeacherId())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Professor não encontrado"
            ));

        if (authorizationService.getUserRole(teacher.getId(), dto.getCompanyId()).equals(Role.STUDENT)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário sem autorização");
        }

        finalDto.setName(dto.getName());
        finalDto.setMaxStudents(dto.getMaxStudents());
        finalDto.setLanguage(dto.getLanguage());
        finalDto.setLevel(dto.getLevel());
        finalDto.setCompany(company);
        finalDto.setTeacher(teacher);
        finalDto.setStartDate(dto.getStartDate());
        finalDto.setEndDate(dto.getEndDate());

        CourseClass savedClass = courseRepository.save(finalDto);
        classCreatedProducer.publish(
                new ClassCreatedEvent(
                        savedClass.getId(),
                        savedClass.getName(),
                        savedClass.getCompany().getId()
                )
        );
        return MapperUtil.parseObject(finalDto, CourseClassResponseDTO.class);
    }

    @Transactional(readOnly = true)
    public CourseClassResponseDTO findById(UUID id){
        CourseClass course = courseRepository.findByIdWithStudents(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        requireCourseClassAccess(course);

        if (course.getEndDate() != null &&
                course.getEndDate().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Turma está desativada"
            );
        }

        CourseClassResponseDTO dto =
                MapperUtil.parseObject(course, CourseClassResponseDTO.class);

        List<StudentSummaryDTO> students = course.getStudents()
                .stream()
                .map(enrollment -> {
                    User student = enrollment.getStudent();

                    StudentSummaryDTO s = new StudentSummaryDTO();
                    s.setId(student.getId());
                    s.setName(student.getName());
                    s.setEmail(student.getEmail());
                    s.setBirth(student.getBirth());

                    return s;
                })
                .toList();

        dto.setStudents(students);
        return dto;
    }

    @Transactional
    public CourseClassResponseDTO update(UUID id, CourseClassUpdateDTO dto){
        CourseClass course = courseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        Company company = course.getCompany();
        authorizationService.require(Role.HEADTEACHER, company.getId());

        if (dto.getTeacherId() != null) {
            User teacher = userRepository.findById(dto.getTeacherId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Professor não encontrado"
                    ));

            if (authorizationService.getUserRole(teacher.getId(), company.getId()).equals(Role.STUDENT)){
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário sem autorização");
            }

            course.setTeacher(teacher);
        }

        if (dto.getLanguage() != null) {
            course.setLanguage(dto.getLanguage());
        }

        if (dto.getLevel() != null) {
            course.setLevel(dto.getLevel());
        }

        if (dto.getName() != null) {
            course.setName(dto.getName());
        }

        if (dto.getMaxStudents() != null) {
            course.setMaxStudents(dto.getMaxStudents());
        }

        if (dto.getStartDate() != null) {
            course.setStartDate(dto.getStartDate());
        }

        if (dto.getEndDate() != null) {
            course.setEndDate(dto.getEndDate());
        }

        return MapperUtil.parseObject(course, CourseClassResponseDTO.class);
    }

    @Transactional
    public void deleteById(UUID id){
        CourseClass course = courseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        Company company = course.getCompany();
        authorizationService.require(Role.HEADTEACHER, company.getId());
        courseRepository.deleteById(id);
    }

    //TODO: refact
    @Transactional(readOnly = true)
    public List<CourseClassSummaryDTO> findMyCourseClasses() {
        User loggedUser = authenticatedUserService.get();

        List<UserCompanyResponse> companies =
                userCompanyService.getMyCompaniesAndRoles();

        List<CourseClass> classes = new ArrayList<>();

        for (UserCompanyResponse company : companies) {
            switch (company.getRole()) {
                case Role.STUDENT -> classes.addAll(
                        courseRepository.findClassesByStudentId(
                                loggedUser.getId()
                        )
                );

                case Role.TEACHER -> classes.addAll(
                        courseRepository.findByTeacherIdAndCompanyId(
                                loggedUser.getId(),
                                company.getCompanyId()
                        )
                );

                case Role.HEADTEACHER, Role.ADMIN, Role.PRINCIPAL -> classes.addAll(
                        courseRepository.findByCompanyIdWithTeacher(
                                company.getCompanyId()
                        )
                );
            }
        }

        return toSummaries(classes);
    }

    @Transactional(readOnly = true)
    public List<CourseClassSummaryDTO> findCoursesByCompany(UUID companyId){
        authorizationService.require(Role.TEACHER, companyId);

        return toSummaries(courseRepository.findByCompanyIdWithTeacher(companyId));
    }

    @Transactional(readOnly = true)
    public List<StudentDTO> findStudentsByCourseClass(UUID id){
        CourseClass course = courseRepository.findByIdWithStudents(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        requireCourseClassAccess(course);

        return course.getStudents()
                .stream()
                .filter(enrollment -> enrollment.getStudent().isActive())
                .map(enrollment -> {
                    User student = enrollment.getStudent();

                    StudentDTO s = new StudentDTO();
                    s.setId(student.getId());
                    s.setName(student.getName());
                    s.setEmail(student.getEmail());
                    s.setProfilePhoto(student.getProfilePhoto());
                    s.setBirth(student.getBirth());
                    return s;
                })
                .toList();
    }

    /**
     * Membros da instituição a partir de TEACHER veem qualquer turma dela;
     * alunos veem apenas as turmas em que estão matriculados.
     */
    private void requireCourseClassAccess(CourseClass course) {
        Role role = authorizationService.getRole(course.getCompany().getId());

        if (role.hasPermission(Role.TEACHER)) {
            return;
        }

        boolean enrolled = courseClassStudentRepository.existsByCourseClassIdAndStudentId(
                course.getId(),
                authenticatedUserService.getId()
        );

        if (!enrolled) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário sem autorização");
        }
    }

    private List<CourseClassSummaryDTO> toSummaries(List<CourseClass> classes) {
        // Deduplica por id: o equals/hashCode do Lombok em CourseClass percorre relações lazy.
        List<CourseClass> distinctClasses = List.copyOf(
                classes.stream()
                        .collect(Collectors.toMap(
                                CourseClass::getId,
                                course -> course,
                                (first, duplicate) -> first,
                                LinkedHashMap::new
                        ))
                        .values()
        );

        if (distinctClasses.isEmpty()) {
            return List.of();
        }

        Map<UUID, Long> studentCounts = courseClassStudentRepository
                .countStudentsByCourseClassIds(
                        distinctClasses.stream().map(CourseClass::getId).toList()
                )
                .stream()
                .collect(Collectors.toMap(
                        CourseClassStudentRepository.StudentCount::getCourseClassId,
                        CourseClassStudentRepository.StudentCount::getTotal
                ));

        return distinctClasses.stream()
                .map(course -> CourseClassMapper.toSummaryDTO(
                        course,
                        studentCounts.getOrDefault(course.getId(), 0L)
                ))
                .toList();
    }
}
