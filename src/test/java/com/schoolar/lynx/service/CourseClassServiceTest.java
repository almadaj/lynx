package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.CourseClassSummaryDTO;
import com.schoolar.lynx.domain.dto.StudentDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseClassServiceTest {

    @Mock
    private CourseClassRepository courseRepository;

    @Mock
    private CourseClassStudentRepository courseClassStudentRepository;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @Mock
    private CompanyAuthorizationService authorizationService;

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
