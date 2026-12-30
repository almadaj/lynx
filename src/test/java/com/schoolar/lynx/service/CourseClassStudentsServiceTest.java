package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.StudentsToCourseClassDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseClassStudentsServiceTest {

    @Mock
    private CourseClassStudentRepository repository;

    @Mock
    private CourseClassRepository courseClassRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @InjectMocks
    private CourseClassStudentsService service;

    private UUID companyId;
    private Company company;
    private CourseClass courseClass;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();
        company = new Company();
        company.setId(companyId);
        courseClass = courseClass(company, 10);
    }

    @Test
    void addStudentsShouldEnrollAllStudentsOfTheCompany() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(first, second));
        when(repository.findEnrolledStudentIds(eq(courseClass.getId()), anyCollection())).thenReturn(List.of());
        when(repository.countByCourseClassId(courseClass.getId())).thenReturn(0L);
        when(userRepository.getReferenceById(any())).thenAnswer(invocation -> user(invocation.getArgument(0)));

        service.addStudents(courseClass.getId(), List.of(first, second, first));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CourseClassStudent>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(List.of(first, second),
                captor.getValue().stream().map(enrollment -> enrollment.getStudent().getId()).toList());
        verify(authorizationService).require(Role.HEADTEACHER, companyId);
    }

    @Test
    void addStudentsShouldRejectWholeBatchWhenAUserIsNotAStudentOfTheCompany() {
        UUID student = UUID.randomUUID();
        UUID outsider = UUID.randomUUID();
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(student));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.addStudents(courseClass.getId(), List.of(student, outsider)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void addStudentsShouldRejectAlreadyEnrolledStudent() {
        UUID student = UUID.randomUUID();
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(student));
        when(repository.findEnrolledStudentIds(eq(courseClass.getId()), anyCollection())).thenReturn(List.of(student));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.addStudents(courseClass.getId(), List.of(student)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void addStudentsShouldRejectBatchThatExceedsCapacity() {
        CourseClass smallClass = courseClass(company, 2);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(courseClassRepository.findById(smallClass.getId())).thenReturn(Optional.of(smallClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(first, second));
        when(repository.findEnrolledStudentIds(eq(smallClass.getId()), anyCollection())).thenReturn(List.of());
        when(repository.countByCourseClassId(smallClass.getId())).thenReturn(1L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.addStudents(smallClass.getId(), List.of(first, second)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void addStudentsShouldRequirePrincipalOnEndedClass() {
        courseClass.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.PRINCIPAL, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.addStudents(courseClass.getId(), List.of(UUID.randomUUID())));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(authorizationService, never()).require(Role.HEADTEACHER, companyId);
        verifyNoInteractions(userCompanyRepository);
    }

    @Test
    void addStudentsShouldAllowPrincipalOnEndedClass() {
        UUID student = UUID.randomUUID();
        courseClass.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(student));
        when(repository.findEnrolledStudentIds(eq(courseClass.getId()), anyCollection())).thenReturn(List.of());
        when(userRepository.getReferenceById(student)).thenReturn(user(student));

        service.addStudents(courseClass.getId(), List.of(student));

        verify(authorizationService).require(Role.PRINCIPAL, companyId);
        verify(repository).saveAll(any());
    }

    @Test
    void addStudentsShouldRejectUserBelowHeadteacher() {
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.HEADTEACHER, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.addStudents(courseClass.getId(), List.of(UUID.randomUUID())));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(userCompanyRepository);
    }

    @Test
    void addStudentShouldWorkForClassWithoutTeacherOrPrincipalTeacher() {
        UUID student = UUID.randomUUID();
        StudentsToCourseClassDTO dto = new StudentsToCourseClassDTO();
        dto.setUserId(student);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(userCompanyRepository.findActiveMemberIdsByRole(eq(companyId), eq(Role.STUDENT), anyCollection()))
                .thenReturn(List.of(student));
        when(repository.findEnrolledStudentIds(eq(courseClass.getId()), anyCollection())).thenReturn(List.of());
        when(userRepository.getReferenceById(student)).thenReturn(user(student));

        service.addStudent(courseClass.getId(), dto);

        verify(repository).saveAll(any());
    }

    @Test
    void removeStudentShouldDeleteEnrollment() {
        UUID student = UUID.randomUUID();
        CourseClassStudent enrollment = new CourseClassStudent();
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(repository.findByCourseClassIdAndStudentId(courseClass.getId(), student))
                .thenReturn(Optional.of(enrollment));

        service.removeStudent(courseClass.getId(), student);

        verify(repository).delete(enrollment);
    }

    @Test
    void removeStudentShouldRequirePrincipalOnEndedClass() {
        courseClass.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.PRINCIPAL, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.removeStudent(courseClass.getId(), UUID.randomUUID()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(repository, never()).delete(any());
    }

    @Test
    void transferStudentShouldRequirePrincipalWhenDestinationIsEnded() {
        CourseClass destination = courseClass(company, 10);
        destination.setEndDate(LocalDateTime.now().minusDays(1));
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(courseClassRepository.findById(destination.getId())).thenReturn(Optional.of(destination));
        lenient().doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.PRINCIPAL, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.transferStudent(courseClass.getId(), UUID.randomUUID(), destination.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(authorizationService).require(Role.HEADTEACHER, companyId);
        verify(repository, never()).save(any());
    }

    @Test
    void removeStudentShouldReturnNotFoundWhenStudentIsNotEnrolled() {
        UUID student = UUID.randomUUID();
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(repository.findByCourseClassIdAndStudentId(courseClass.getId(), student))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.removeStudent(courseClass.getId(), student));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void transferStudentShouldRejectDestinationFromAnotherCompany() {
        Company otherCompany = new Company();
        otherCompany.setId(UUID.randomUUID());
        CourseClass destination = courseClass(otherCompany, 10);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(courseClassRepository.findById(destination.getId())).thenReturn(Optional.of(destination));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.transferStudent(courseClass.getId(), UUID.randomUUID(), destination.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void transferStudentShouldMoveEnrollment() {
        UUID student = UUID.randomUUID();
        CourseClass destination = courseClass(company, 10);
        CourseClassStudent enrollment = new CourseClassStudent();
        enrollment.setCourseClass(courseClass);
        when(courseClassRepository.findById(courseClass.getId())).thenReturn(Optional.of(courseClass));
        when(courseClassRepository.findById(destination.getId())).thenReturn(Optional.of(destination));
        when(repository.findByCourseClassIdAndStudentId(courseClass.getId(), student))
                .thenReturn(Optional.of(enrollment));
        when(repository.countByCourseClassId(destination.getId())).thenReturn(0L);

        service.transferStudent(courseClass.getId(), student, destination.getId());

        assertSame(destination, enrollment.getCourseClass());
        verify(repository).save(enrollment);
    }

    private CourseClass courseClass(Company owner, int maxStudents) {
        CourseClass course = new CourseClass();
        course.setId(UUID.randomUUID());
        course.setCompany(owner);
        course.setMaxStudents(maxStudents);
        return course;
    }

    private User user(UUID id) {
        User user = new User();
        user.setId(id);
        return user;
    }
}
