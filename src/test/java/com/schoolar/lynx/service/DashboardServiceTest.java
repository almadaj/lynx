package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.DashboardDTO;
import com.schoolar.lynx.domain.dto.ManagementDashboardDTO;
import com.schoolar.lynx.domain.dto.StudentDashboardDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock
    private AuthenticatedUserService authUserService;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @Mock
    private StudentDashboardService studentDashboardService;

    @Mock
    private ManagementDashboardService managementDashboardService;

    @InjectMocks
    private DashboardService service;

    private User user;
    private UUID companyId;

    @BeforeEach
    void setup() {
        user = new User();
        user.setId(UUID.randomUUID());
        companyId = UUID.randomUUID();
        when(authUserService.get()).thenReturn(user);
    }

    @Test
    void shouldReturnStudentDashboardWhenUserIsStudentInCompany() {
        StudentDashboardDTO expected = StudentDashboardDTO.builder().build();
        when(authorizationService.getUserRole(user.getId(), companyId)).thenReturn(Role.STUDENT);
        when(studentDashboardService.build(user)).thenReturn(expected);

        DashboardDTO result = service.findMine(companyId);

        assertSame(expected, result);
        assertEquals(Role.STUDENT, result.getRole());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"HEADTEACHER", "PRINCIPAL", "ADMIN"})
    void shouldReturnManagementDashboardForManagementRoles(Role role) {
        ManagementDashboardDTO expected = ManagementDashboardDTO.builder().role(role).build();
        when(authorizationService.getUserRole(user.getId(), companyId)).thenReturn(role);
        when(managementDashboardService.build(companyId, role)).thenReturn(expected);

        DashboardDTO result = service.findMine(companyId);

        assertSame(expected, result);
        assertEquals(role, result.getRole());
        verifyNoInteractions(studentDashboardService);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "TEACHER")
    void shouldRejectRolesWithoutDashboardYet(Role role) {
        when(authorizationService.getUserRole(user.getId(), companyId)).thenReturn(role);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findMine(companyId));

        assertEquals(HttpStatus.NOT_IMPLEMENTED, ex.getStatusCode());
        verifyNoInteractions(studentDashboardService, managementDashboardService);
    }

    @Test
    void shouldPropagateForbiddenWhenUserDoesNotBelongToCompany() {
        when(authorizationService.getUserRole(user.getId(), companyId))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não pertence à empresa."));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findMine(companyId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(studentDashboardService, managementDashboardService);
    }
}
