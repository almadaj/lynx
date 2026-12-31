package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.ChangeUserStatusDTO;
import com.schoolar.lynx.domain.dto.PromoteUserDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.UserCompanyMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserCompanyServiceTest {

    @Mock
    private AuthenticatedUserService authUserService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @Mock
    private UserCompanyMapper userCompanyMapper;

    @InjectMocks
    private UserCompanyService service;

    private UUID companyId;
    private Company company;
    private User loggedUser;
    private User targetUser;
    private UserCompany targetMembership;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();

        User founder = user();
        loggedUser = user();
        targetUser = user();

        company = new Company();
        company.setId(companyId);
        company.setPrincipalTeacher(founder);

        targetMembership = new UserCompany();
        targetMembership.setId(UUID.randomUUID());
        targetMembership.setUser(targetUser);
        targetMembership.setCompany(company);
        targetMembership.setActive(true);
    }

    // ===============================
    // promoteToNewRole
    // ===============================
    @Test
    void headteacherCannotPromoteToOwnRole() {
        assertPromotionForbidden(Role.HEADTEACHER, Role.TEACHER, Role.HEADTEACHER);
    }

    @Test
    void headteacherCannotPromoteToPrincipal() {
        assertPromotionForbidden(Role.HEADTEACHER, Role.TEACHER, Role.PRINCIPAL);
    }

    @Test
    void headteacherCannotChangeAnotherHeadteacher() {
        assertPromotionForbidden(Role.HEADTEACHER, Role.HEADTEACHER, Role.TEACHER);
    }

    @Test
    void headteacherCannotChangePrincipalWhoIsNotTheFounder() {
        assertPromotionForbidden(Role.HEADTEACHER, Role.PRINCIPAL, Role.TEACHER);
    }

    @Test
    void headteacherCanPromoteStudentToTeacher() {
        assertPromotionAllowed(Role.HEADTEACHER, Role.STUDENT, Role.TEACHER);
    }

    @Test
    void principalCanPromoteTeacherToHeadteacher() {
        assertPromotionAllowed(Role.PRINCIPAL, Role.TEACHER, Role.HEADTEACHER);
    }

    @Test
    void principalCannotPromoteToPrincipal() {
        assertPromotionForbidden(Role.PRINCIPAL, Role.HEADTEACHER, Role.PRINCIPAL);
    }

    @Test
    void founderRoleCannotBeChanged() {
        when(authUserService.get()).thenReturn(loggedUser);
        when(userRepository.findById(company.getPrincipalTeacher().getId()))
                .thenReturn(Optional.of(company.getPrincipalTeacher()));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.promoteToNewRole(companyId, promoteDto(company.getPrincipalTeacher(), Role.TEACHER)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(userCompanyRepository, never()).save(any());
    }

    // ===============================
    // changeUserStatus
    // ===============================
    @Test
    void headteacherCannotDeactivateAnotherHeadteacher() {
        stubStatusChange(Role.HEADTEACHER, Role.HEADTEACHER);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.changeUserStatus(companyId, statusDto(false)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(targetMembership.getActive());
        verify(userCompanyRepository, never()).save(any());
    }

    @Test
    void headteacherCanDeactivateTeacher() {
        stubStatusChange(Role.HEADTEACHER, Role.TEACHER);

        service.changeUserStatus(companyId, statusDto(false));

        assertFalse(targetMembership.getActive());
        verify(userCompanyRepository).save(targetMembership);
    }

    // ===============================
    // getMemberById
    // ===============================
    @Test
    void getMemberShouldRejectUserBelowTeacher() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente"))
                .when(authorizationService).require(Role.TEACHER, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.getMemberById(companyId, targetMembership.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(userCompanyRepository);
    }

    private void assertPromotionForbidden(Role loggedRole, Role targetRole, Role newRole) {
        stubPromotion(loggedRole, targetRole);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.promoteToNewRole(companyId, promoteDto(targetUser, newRole)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals(targetRole, targetMembership.getRole());
        verify(userCompanyRepository, never()).save(any());
    }

    private void assertPromotionAllowed(Role loggedRole, Role targetRole, Role newRole) {
        stubPromotion(loggedRole, targetRole);

        service.promoteToNewRole(companyId, promoteDto(targetUser, newRole));

        assertEquals(newRole, targetMembership.getRole());
        verify(userCompanyRepository).save(targetMembership);
    }

    private void stubPromotion(Role loggedRole, Role targetRole) {
        targetMembership.setRole(targetRole);

        when(authUserService.get()).thenReturn(loggedUser);
        when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userCompanyRepository.findByUserIdAndCompanyId(targetUser.getId(), companyId))
                .thenReturn(Optional.of(targetMembership));
        when(authorizationService.getRole(companyId)).thenReturn(loggedRole);
    }

    private void stubStatusChange(Role loggedRole, Role targetRole) {
        targetMembership.setRole(targetRole);

        when(authUserService.get()).thenReturn(loggedUser);
        when(userCompanyRepository.findByIdAndCompanyId(targetMembership.getId(), companyId))
                .thenReturn(Optional.of(targetMembership));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(authorizationService.getRole(companyId)).thenReturn(loggedRole);
    }

    private PromoteUserDTO promoteDto(User user, Role role) {
        PromoteUserDTO dto = new PromoteUserDTO();
        dto.setUserId(user.getId());
        dto.setRole(role);
        return dto;
    }

    private ChangeUserStatusDTO statusDto(boolean status) {
        ChangeUserStatusDTO dto = new ChangeUserStatusDTO();
        dto.setUserCompanyId(targetMembership.getId());
        dto.setStatus(status);
        return dto;
    }

    private static User user() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }
}
