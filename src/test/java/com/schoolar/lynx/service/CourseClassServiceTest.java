package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.CourseClassCreateDTO;
import com.schoolar.lynx.domain.dto.CourseClassResponseDTO;
import com.schoolar.lynx.domain.dto.CourseClassScheduleDTO;
import com.schoolar.lynx.domain.dto.CourseClassSummaryDTO;
import com.schoolar.lynx.domain.dto.CourseClassUpdateDTO;
import com.schoolar.lynx.domain.dto.UserCompanyResponse;
import com.schoolar.lynx.domain.dto.StudentDTO;
import com.schoolar.lynx.domain.enums.CourseClassStatus;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassSchedule;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.notification.messaging.producer.ClassCreatedProducer;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassScheduleRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseClassServiceTest {

    @Mock
    private CourseClassRepository courseRepository;

    @Mock
    private CourseClassStudentRepository courseClassStudentRepository;

    @Mock
    private CourseClassScheduleRepository scheduleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private ClassCreatedProducer classCreatedProducer;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @Mock
    private UserCompanyService userCompanyService;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @Mock
    private StorageService storageService;

    @Mock
    private QuestionAssignmentService questionAssignmentService;

    @InjectMocks
    private CourseClassService service;

    private UUID companyId;
    private UUID loggedUserId;
    private Company company;
    private User teacher;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();
        loggedUserId = UUID.randomUUID();

        company = new Company();
        company.setId(companyId);

        teacher = new User();
        teacher.setId(UUID.randomUUID());
        teacher.setName("Joao Teacher");
        teacher.setEmail("teacher@email.com");
    }

    @Test
    void findStudentsShouldAllowEnrolledStudent() {
        CourseClass course = courseClassWithStudent(activeStudent());
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.STUDENT);
        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(courseClassStudentRepository.existsByCourseClassIdAndStudentId(course.getId(), loggedUserId))
                .thenReturn(true);

        List<StudentDTO> students = service.findStudentsByCourseClass(course.getId());

        assertEquals(1, students.size());
    }

    @Test
    void findStudentsShouldRejectStudentNotEnrolledInTheClass() {
        CourseClass course = courseClassWithStudent(activeStudent());
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.STUDENT);
        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(courseClassStudentRepository.existsByCourseClassIdAndStudentId(course.getId(), loggedUserId))
                .thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.findStudentsByCourseClass(course.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void findStudentsShouldAllowTeacherOfTheCompanyWithoutEnrollmentCheck() {
        CourseClass course = courseClassWithStudent(activeStudent());
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.TEACHER);

        List<StudentDTO> students = service.findStudentsByCourseClass(course.getId());

        assertEquals(1, students.size());
        verifyNoInteractions(courseClassStudentRepository);
    }

    @Test
    void findStudentsShouldReturnPresignedProfilePhotoUrl() {
        User student = activeStudent();
        student.setProfilePhoto("profile-photos/student.png");
        CourseClass course = courseClassWithStudent(student);
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.TEACHER);
        when(storageService.getUrl("profile-photos/student.png")).thenReturn("https://bucket/signed-url");

        List<StudentDTO> students = service.findStudentsByCourseClass(course.getId());

        assertEquals("https://bucket/signed-url", students.get(0).getProfilePhoto());
    }

    @Test
    void deleteShouldRejectClassWithStudents() {
        CourseClass course = courseClass();
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(courseClassStudentRepository.countByCourseClassId(course.getId())).thenReturn(2L);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.deleteById(course.getId()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(courseRepository, never()).deleteById(any());
        verifyNoInteractions(questionAssignmentService);
    }

    @Test
    void deleteShouldRemoveListsAndClassWithoutStudents() {
        CourseClass course = courseClass();
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(courseClassStudentRepository.countByCourseClassId(course.getId())).thenReturn(0L);

        service.deleteById(course.getId());

        verify(authorizationService).require(Role.HEADTEACHER, companyId);
        InOrder order = inOrder(questionAssignmentService, courseRepository);
        order.verify(questionAssignmentService).deleteAllByCourseClass(course.getId());
        order.verify(courseRepository).deleteById(course.getId());
    }

    @Test
    void findByIdShouldRejectUserOutsideTheCompany() {
        CourseClass course = courseClassWithStudent(activeStudent());
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não pertence à empresa.")
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.findById(course.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void findCoursesByCompanyShouldReturnStudentCountInsteadOfStudents() {
        CourseClass withStudents = courseClass();
        CourseClass empty = courseClass();
        empty.setTeacher(null);
        when(courseRepository.findByCompanyIdWithTeacher(companyId)).thenReturn(List.of(withStudents, empty));
        when(courseClassStudentRepository.countStudentsByCourseClassIds(any()))
                .thenReturn(List.of(studentCount(withStudents.getId(), 3L)));

        List<CourseClassSummaryDTO> result = service.findCoursesByCompany(companyId);

        assertEquals(2, result.size());
        assertEquals(3L, result.get(0).getStudentCount());
        assertEquals("Joao Teacher", result.get(0).getTeacher().getName());
        assertEquals(0L, result.get(1).getStudentCount());
        assertNull(result.get(1).getTeacher());
        verify(authorizationService).require(Role.TEACHER, companyId);
    }

    @Test
    void findCoursesByCompanyShouldSkipCountQueryWhenThereAreNoClasses() {
        when(courseRepository.findByCompanyIdWithTeacher(companyId)).thenReturn(List.of());

        assertTrue(service.findCoursesByCompany(companyId).isEmpty());
        verifyNoInteractions(courseClassStudentRepository);
    }

    @Test
    void createShouldAllowClassWithoutSchedules() {
        CourseClassCreateDTO dto = new CourseClassCreateDTO();
        dto.setName("B1 Noite");
        dto.setMaxStudents(10);
        dto.setCompanyId(companyId);
        dto.setTeacherId(teacher.getId());
        dto.setStartDate(LocalDateTime.now());
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRepository.findById(teacher.getId())).thenReturn(Optional.of(teacher));
        when(authorizationService.getUserRole(teacher.getId(), companyId)).thenReturn(Role.TEACHER);
        when(courseRepository.save(any())).thenAnswer(invocation -> {
            CourseClass saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        CourseClassResponseDTO result = service.create(dto);

        assertTrue(result.getSchedules().isEmpty());
    }

    @Test
    void createShouldSaveSchedules() {
        CourseClassCreateDTO dto = new CourseClassCreateDTO();
        dto.setMaxStudents(10);
        dto.setCompanyId(companyId);
        dto.setTeacherId(teacher.getId());
        dto.setStartDate(LocalDateTime.now());
        dto.setSchedules(List.of(
                schedule(DayOfWeek.THURSDAY, 19, 20),
                schedule(DayOfWeek.TUESDAY, 18, 19)
        ));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userRepository.findById(teacher.getId())).thenReturn(Optional.of(teacher));
        when(authorizationService.getUserRole(teacher.getId(), companyId)).thenReturn(Role.TEACHER);
        when(courseRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CourseClassResponseDTO result = service.create(dto);

        assertEquals(2, result.getSchedules().size());
        assertEquals(DayOfWeek.TUESDAY, result.getSchedules().get(0).getDayOfWeek());
        assertEquals(DayOfWeek.THURSDAY, result.getSchedules().get(1).getDayOfWeek());
    }

    @Test
    void updateShouldChangeTeacherNameAndLevel() {
        CourseClass course = courseClass();
        User newTeacher = new User();
        newTeacher.setId(UUID.randomUUID());
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setName("Novo nome");
        dto.setLevel(com.schoolar.lynx.domain.enums.LanguageLevel.B2);
        dto.setTeacherId(newTeacher.getId());
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(userRepository.findById(newTeacher.getId())).thenReturn(Optional.of(newTeacher));
        when(authorizationService.getUserRole(newTeacher.getId(), companyId)).thenReturn(Role.TEACHER);

        service.update(course.getId(), dto);

        assertEquals("Novo nome", course.getName());
        assertEquals(com.schoolar.lynx.domain.enums.LanguageLevel.B2, course.getLevel());
        assertSame(newTeacher, course.getTeacher());
        verify(authorizationService).require(Role.HEADTEACHER, companyId);
    }

    @Test
    void updateShouldRejectStudentAsTeacher() {
        CourseClass course = courseClass();
        UUID studentId = UUID.randomUUID();
        User student = new User();
        student.setId(studentId);
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setTeacherId(studentId);
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(authorizationService.getUserRole(studentId, companyId)).thenReturn(Role.STUDENT);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void updateShouldRejectEndDateBeforeStartDate() {
        CourseClass course = courseClass();
        course.setStartDate(LocalDateTime.of(2027, 2, 1, 0, 0));
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setEndDate(LocalDateTime.of(2027, 1, 1, 0, 0));
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertNull(course.getEndDate());
    }

    @Test
    void updateShouldRejectMaxStudentsBelowEnrolledCount() {
        CourseClass course = courseClass();
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setMaxStudents(2);
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(courseClassStudentRepository.countByCourseClassId(course.getId())).thenReturn(3L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void updateShouldRejectOverlappingSchedulesOnTheSameDay() {
        CourseClass course = courseClass();
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setSchedules(List.of(
                new CourseClassScheduleDTO(DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(20, 30)),
                new CourseClassScheduleDTO(DayOfWeek.MONDAY, LocalTime.of(20, 0), LocalTime.of(21, 0))
        ));
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void updateShouldRejectScheduleEndingBeforeItStarts() {
        CourseClass course = courseClass();
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setSchedules(List.of(schedule(DayOfWeek.MONDAY, 19, 18)));
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void updateShouldKeepSchedulesWhenFieldIsNull() {
        CourseClass course = courseClass();
        course.getSchedules().add(scheduleEntity(course, DayOfWeek.MONDAY, 19, 20));
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setName("Outro nome");
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        CourseClassResponseDTO result = service.update(course.getId(), dto);

        assertEquals(1, result.getSchedules().size());
        verify(courseRepository, never()).flush();
    }

    @Test
    void updateShouldReplaceSchedulesWhenListIsSent() {
        CourseClass course = courseClass();
        course.getSchedules().add(scheduleEntity(course, DayOfWeek.MONDAY, 19, 20));
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setSchedules(List.of(
                schedule(DayOfWeek.TUESDAY, 18, 19),
                schedule(DayOfWeek.THURSDAY, 19, 20)
        ));
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        CourseClassResponseDTO result = service.update(course.getId(), dto);

        assertEquals(List.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
                result.getSchedules().stream().map(CourseClassScheduleDTO::getDayOfWeek).toList());
        verify(courseRepository).flush();
    }

    @Test
    void updateShouldRemoveAllSchedulesWhenEmptyListIsSent() {
        CourseClass course = courseClass();
        course.getSchedules().add(scheduleEntity(course, DayOfWeek.MONDAY, 19, 20));
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setSchedules(List.of());
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        CourseClassResponseDTO result = service.update(course.getId(), dto);

        assertTrue(result.getSchedules().isEmpty());
        assertTrue(course.getSchedules().isEmpty());
    }

    @Test
    void findCoursesByCompanyShouldReturnSchedulesWithSingleQuery() {
        CourseClass first = courseClass();
        CourseClass second = courseClass();
        when(courseRepository.findByCompanyIdWithTeacher(companyId)).thenReturn(List.of(first, second));
        when(scheduleRepository.findByCourseClassIdIn(any())).thenReturn(List.of(
                scheduleEntity(first, DayOfWeek.WEDNESDAY, 19, 20),
                scheduleEntity(first, DayOfWeek.MONDAY, 19, 20)
        ));

        List<CourseClassSummaryDTO> result = service.findCoursesByCompany(companyId);

        assertEquals(List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                result.get(0).getSchedules().stream().map(CourseClassScheduleDTO::getDayOfWeek).toList());
        assertTrue(result.get(1).getSchedules().isEmpty());
        verify(scheduleRepository, times(1)).findByCourseClassIdIn(any());
    }

    @Test
    void findByIdShouldAllowTeacherToViewEndedClass() {
        CourseClass course = courseClassWithStudent(activeStudent());
        course.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.TEACHER);

        CourseClassResponseDTO result = service.findById(course.getId());

        assertEquals(course.getId(), result.getId());
    }

    @Test
    void findByIdShouldRejectEnrolledStudentOnEndedClass() {
        CourseClass course = courseClassWithStudent(activeStudent());
        course.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.STUDENT);
        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(courseClassStudentRepository.existsByCourseClassIdAndStudentId(course.getId(), loggedUserId))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.findById(course.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void findStudentsShouldRejectEnrolledStudentOnEndedClass() {
        CourseClass course = courseClassWithStudent(activeStudent());
        course.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseRepository.findByIdWithStudents(course.getId())).thenReturn(Optional.of(course));
        when(authorizationService.getRole(companyId)).thenReturn(Role.STUDENT);
        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(courseClassStudentRepository.existsByCourseClassIdAndStudentId(course.getId(), loggedUserId))
                .thenReturn(true);

        assertThrows(ResponseStatusException.class,
                () -> service.findStudentsByCourseClass(course.getId()));
    }

    @Test
    void updateShouldRequireHeadteacherOnActiveClass() {
        CourseClass course = courseClass();
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setName("Outro nome");
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));

        service.update(course.getId(), dto);

        verify(authorizationService).require(Role.HEADTEACHER, companyId);
    }

    @Test
    void updateShouldRequirePrincipalOnEndedClass() {
        CourseClass course = courseClass();
        course.setStartDate(LocalDateTime.now().minusDays(60));
        course.setEndDate(LocalDateTime.now().minusDays(1));
        CourseClassUpdateDTO dto = new CourseClassUpdateDTO();
        dto.setName("Outro nome");
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.PRINCIPAL, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.update(course.getId(), dto));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("English A1 - Turma 01", course.getName());
    }

    @Test
    void findMyCourseClassesShouldReturnActiveClassesForStudents() {
        User student = activeStudent();
        when(authenticatedUserService.get()).thenReturn(student);
        when(userCompanyService.getMyCompaniesAndRoles()).thenReturn(List.of(membership(Role.STUDENT)));
        when(courseRepository.findActiveClassesByStudentIdAndCompanyId(eq(student.getId()), eq(companyId), any()))
                .thenReturn(List.of(courseClass()));

        List<CourseClassSummaryDTO> result = service.findMyCourseClasses(CourseClassStatus.ACTIVE);

        assertEquals(1, result.size());
    }

    @Test
    void findMyCourseClassesShouldNotReturnEndedClassesToStudents() {
        when(authenticatedUserService.get()).thenReturn(activeStudent());
        when(userCompanyService.getMyCompaniesAndRoles()).thenReturn(List.of(membership(Role.STUDENT)));

        List<CourseClassSummaryDTO> result = service.findMyCourseClasses(CourseClassStatus.INACTIVE);

        assertTrue(result.isEmpty());
        verifyNoInteractions(courseRepository);
    }

    @Test
    void findMyCourseClassesShouldFilterTeacherClassesByStatus() {
        User loggedTeacher = teacher;
        CourseClass ended = courseClass();
        ended.setEndDate(LocalDateTime.now().minusDays(1));
        when(authenticatedUserService.get()).thenReturn(loggedTeacher);
        when(userCompanyService.getMyCompaniesAndRoles()).thenReturn(List.of(membership(Role.TEACHER)));
        when(courseRepository.findByTeacherIdAndCompanyIdAndActive(
                eq(loggedTeacher.getId()), eq(companyId), eq(false), any()))
                .thenReturn(List.of(ended));

        List<CourseClassSummaryDTO> result = service.findMyCourseClasses(CourseClassStatus.INACTIVE);

        assertEquals(1, result.size());
    }

    @Test
    void findMyCourseClassesShouldFilterCompanyClassesByStatusForManagers() {
        when(authenticatedUserService.get()).thenReturn(teacher);
        when(userCompanyService.getMyCompaniesAndRoles()).thenReturn(List.of(membership(Role.HEADTEACHER)));
        when(courseRepository.findByCompanyIdAndActive(eq(companyId), eq(true), any()))
                .thenReturn(List.of(courseClass()));

        List<CourseClassSummaryDTO> result = service.findMyCourseClasses(CourseClassStatus.ACTIVE);

        assertEquals(1, result.size());
        verify(courseRepository).findByCompanyIdAndActive(eq(companyId), eq(true), any());
    }

    private UserCompanyResponse membership(Role role) {
        UserCompanyResponse membership = new UserCompanyResponse();
        membership.setCompanyId(companyId);
        membership.setRole(role);
        return membership;
    }

    private CourseClassScheduleDTO schedule(DayOfWeek day, int startHour, int endHour) {
        return new CourseClassScheduleDTO(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private CourseClassSchedule scheduleEntity(CourseClass course, DayOfWeek day, int startHour, int endHour) {
        CourseClassSchedule schedule = new CourseClassSchedule();
        schedule.setCourseClass(course);
        schedule.setDayOfWeek(day);
        schedule.setStartTime(LocalTime.of(startHour, 0));
        schedule.setEndTime(LocalTime.of(endHour, 0));
        return schedule;
    }

    private CourseClass courseClass() {
        CourseClass course = new CourseClass();
        course.setId(UUID.randomUUID());
        course.setName("English A1 - Turma 01");
        course.setCompany(company);
        course.setTeacher(teacher);
        course.setStudents(new ArrayList<>());
        return course;
    }

    private CourseClass courseClassWithStudent(User student) {
        CourseClass course = courseClass();
        CourseClassStudent enrollment = new CourseClassStudent();
        enrollment.setCourseClass(course);
        enrollment.setStudent(student);
        course.getStudents().add(enrollment);
        return course;
    }

    private User activeStudent() {
        User student = new User();
        student.setId(UUID.randomUUID());
        student.setName("Student");
        student.setActive(true);
        return student;
    }

    private CourseClassStudentRepository.StudentCount studentCount(UUID courseClassId, long total) {
        return new CourseClassStudentRepository.StudentCount() {
            @Override
            public UUID getCourseClassId() {
                return courseClassId;
            }

            @Override
            public Long getTotal() {
                return total;
            }
        };
    }
}
