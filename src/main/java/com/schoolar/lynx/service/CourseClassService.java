package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.CourseClassStatus;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.CourseClassMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassSchedule;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.event.courseClass.ClassCreatedEvent;
import com.schoolar.lynx.notification.messaging.producer.ClassCreatedProducer;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassScheduleRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.StorageService;
import com.schoolar.lynx.utils.MapperUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
    private final CourseClassScheduleRepository scheduleRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final AuthenticatedUserService authenticatedUserService;
    private final CompanyAuthorizationService authorizationService;
    private final UserCompanyService userCompanyService;
    private final ClassCreatedProducer classCreatedProducer;
    private final StorageService storageService;
    private final QuestionAssignmentService questionAssignmentService;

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

        if (dto.getSchedules() != null) {
            validateSchedules(dto.getSchedules());
            addSchedules(finalDto, dto.getSchedules());
        }

        CourseClass savedClass = courseRepository.save(finalDto);
        classCreatedProducer.publish(
                new ClassCreatedEvent(
                        savedClass.getId(),
                        savedClass.getName(),
                        savedClass.getCompany().getId()
                )
        );
        return toResponse(savedClass);
    }

    @Transactional(readOnly = true)
    public CourseClassResponseDTO findById(UUID id){
        CourseClass course = courseRepository.findByIdWithStudents(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        requireCourseClassAccess(course);

        return toResponse(course);
    }

    @Transactional
    public CourseClassResponseDTO update(UUID id, CourseClassUpdateDTO dto){
        CourseClass course = courseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Turma não encontrada"
                ));

        Company company = course.getCompany();
        authorizationService.require(course.requiredRoleToManage(), company.getId());

        validateDateRange(
                dto.getStartDate() != null ? dto.getStartDate() : course.getStartDate(),
                dto.getEndDate() != null ? dto.getEndDate() : course.getEndDate()
        );

        if (dto.getMaxStudents() != null &&
                dto.getMaxStudents() < courseClassStudentRepository.countByCourseClassId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limite de alunos menor que o número de alunos matriculados"
            );
        }

        if (dto.getSchedules() != null) {
            validateSchedules(dto.getSchedules());
        }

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

        if (dto.getSchedules() != null) {
            replaceSchedules(course, dto.getSchedules());
        }

        return toResponse(course);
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

        if (courseClassStudentRepository.countByCourseClassId(id) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Remova os alunos da turma antes de excluí-la"
            );
        }

        questionAssignmentService.deleteAllByCourseClass(id);
        courseRepository.deleteById(id);
    }

    /**
     * Aluno só recebe turmas ativas: pedir as encerradas não retorna nada para os vínculos de aluno.
     * TEACHER e acima escolhem entre ativas e encerradas.
     */
    @Transactional(readOnly = true)
    public List<CourseClassSummaryDTO> findMyCourseClasses(CourseClassStatus status) {
        User loggedUser = authenticatedUserService.get();
        boolean active = status == CourseClassStatus.ACTIVE;
        LocalDateTime now = LocalDateTime.now();

        List<UserCompanyResponse> companies =
                userCompanyService.getMyCompaniesAndRoles();

        List<CourseClass> classes = new ArrayList<>();

        for (UserCompanyResponse company : companies) {
            switch (company.getRole()) {
                case Role.STUDENT -> {
                    if (active) {
                        classes.addAll(
                                courseRepository.findActiveClassesByStudentIdAndCompanyId(
                                        loggedUser.getId(),
                                        company.getCompanyId(),
                                        now
                                )
                        );
                    }
                }

                case Role.TEACHER -> classes.addAll(
                        courseRepository.findByTeacherIdAndCompanyIdAndActive(
                                loggedUser.getId(),
                                company.getCompanyId(),
                                active,
                                now
                        )
                );

                case Role.HEADTEACHER, Role.ADMIN, Role.PRINCIPAL -> classes.addAll(
                        courseRepository.findByCompanyIdAndActive(
                                company.getCompanyId(),
                                active,
                                now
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
                    s.setProfilePhoto(storageService.getUrl(student.getProfilePhoto()));
                    s.setBirth(student.getBirth());
                    return s;
                })
                .toList();
    }

    private CourseClassResponseDTO toResponse(CourseClass course) {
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
        dto.setSchedules(CourseClassMapper.toScheduleDTOs(course.getSchedules()));
        return dto;
    }

    private void validateDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate != null && endDate != null && !endDate.isAfter(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Data de término deve ser posterior à data de início"
            );
        }
    }

    private void validateSchedules(List<CourseClassScheduleDTO> schedules) {
        List<CourseClassScheduleDTO> sorted = schedules.stream()
                .sorted(Comparator.comparing(CourseClassScheduleDTO::getDayOfWeek)
                        .thenComparing(CourseClassScheduleDTO::getStartTime))
                .toList();

        for (int i = 0; i < sorted.size(); i++) {
            CourseClassScheduleDTO current = sorted.get(i);

            if (!current.getEndTime().isAfter(current.getStartTime())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Horário de término deve ser posterior ao horário de início"
                );
            }

            if (i > 0) {
                CourseClassScheduleDTO previous = sorted.get(i - 1);

                if (previous.getDayOfWeek() == current.getDayOfWeek() &&
                        current.getStartTime().isBefore(previous.getEndTime())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Existem horários sobrepostos no mesmo dia"
                    );
                }
            }
        }
    }

    /**
     * O flush entre a remoção e a inclusão é necessário: o Hibernate executa INSERT antes
     * de DELETE, e reenviar um horário já existente violaria uk_course_class_schedule_slot.
     */
    private void replaceSchedules(CourseClass course, List<CourseClassScheduleDTO> schedules) {
        course.getSchedules().clear();
        courseRepository.flush();
        addSchedules(course, schedules);
    }

    private void addSchedules(CourseClass course, List<CourseClassScheduleDTO> schedules) {
        for (CourseClassScheduleDTO dto : schedules) {
            CourseClassSchedule schedule = new CourseClassSchedule();
            schedule.setCourseClass(course);
            schedule.setDayOfWeek(dto.getDayOfWeek());
            schedule.setStartTime(dto.getStartTime());
            schedule.setEndTime(dto.getEndTime());
            course.getSchedules().add(schedule);
        }
    }

    /**
     * Membros da instituição a partir de TEACHER veem qualquer turma dela, inclusive encerradas;
     * alunos veem apenas as turmas ativas em que estão matriculados.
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

        if (!course.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Turma encerrada");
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

        List<UUID> classIds = distinctClasses.stream().map(CourseClass::getId).toList();

        Map<UUID, Long> studentCounts = courseClassStudentRepository
                .countStudentsByCourseClassIds(classIds)
                .stream()
                .collect(Collectors.toMap(
                        CourseClassStudentRepository.StudentCount::getCourseClassId,
                        CourseClassStudentRepository.StudentCount::getTotal
                ));

        Map<UUID, List<CourseClassSchedule>> schedulesByClass = scheduleRepository
                .findByCourseClassIdIn(classIds)
                .stream()
                .collect(Collectors.groupingBy(schedule -> schedule.getCourseClass().getId()));

        return distinctClasses.stream()
                .map(course -> CourseClassMapper.toSummaryDTO(
                        course,
                        studentCounts.getOrDefault(course.getId(), 0L),
                        schedulesByClass.getOrDefault(course.getId(), List.of())
                ))
                .toList();
    }
}
