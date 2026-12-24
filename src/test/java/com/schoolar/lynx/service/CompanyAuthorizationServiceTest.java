package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyAuthorizationServiceTest {

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @InjectMocks
    private CompanyAuthorizationService service;

    private final User user = User.builder().id(UUID.randomUUID()).build();

    @BeforeEach
    void setUp() {
        when(authenticatedUserService.get()).thenReturn(user);
    }

    private UserCompany membership(Role role) {
        UserCompany uc = new UserCompany();
        uc.setRole(role);
        return uc;
    }

    @Test
    void shouldAllowWhenUserHasRequiredRoleInAnyCompany() {
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(user.getId()))
                .thenReturn(List.of(membership(Role.STUDENT), membership(Role.HEADTEACHER)));

        assertDoesNotThrow(() -> service.requireInAnyCompany(Role.TEACHER));
    }

    @Test
    void shouldRejectWhenUserIsOnlyStudent() {
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(user.getId()))
                .thenReturn(List.of(membership(Role.STUDENT)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.requireInAnyCompany(Role.TEACHER));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void shouldRejectWhenUserHasNoActiveCompany() {
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(user.getId())).thenReturn(List.of());

        assertThrows(ResponseStatusException.class, () -> service.requireInAnyCompany(Role.TEACHER));
    }

    @Test
    void requireShouldAllowActiveMemberWithRequiredRole() {
        UUID companyId = UUID.randomUUID();
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(user.getId(), companyId))
                .thenReturn(Optional.of(membership(Role.HEADTEACHER)));

        assertDoesNotThrow(() -> service.require(Role.TEACHER, companyId));
    }

    @Test
    void requireShouldRejectMemberWhoseMembershipIsInactive() {
        UUID companyId = UUID.randomUUID();
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(user.getId(), companyId))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.require(Role.TEACHER, companyId));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(userCompanyRepository, never()).findByUserIdAndCompanyId(any(), any());
    }
}
