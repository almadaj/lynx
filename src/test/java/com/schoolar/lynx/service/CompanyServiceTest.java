package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.CompanyResponseDTO;
import com.schoolar.lynx.domain.dto.RegisterCompanyDTO;
import com.schoolar.lynx.domain.dto.UpdateCompanyDTO;
import com.schoolar.lynx.domain.dto.UserResponseDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.StorageService;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.UserDetailsImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {
    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserCompanyService userCompanyService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticatedUserService authUserService;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private CompanyService service;

    private UUID companyId;
    private UUID principalId;

    private Company company;
    private User principal;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();
        principalId = UUID.randomUUID();

        principal = new User();
        principal.setId(principalId);

        company = new Company();
        company.setId(companyId);
        company.setPublicName("Sample School");
        company.setCompanyName("Sample School Inc.");
        company.setCnpj("0000000000000");
        company.setEmail("company@inc.com");
        company.setPrincipalTeacher(principal);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCreateCompanySuccessfully() {
        Authentication authentication = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);

        UserDetailsImpl userDetails = mock(UserDetailsImpl.class);

        when(userDetails.getUsername()).thenReturn("user@email.com");

        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);

        SecurityContextHolder.setContext(securityContext);


        RegisterCompanyDTO dto = new RegisterCompanyDTO();
        dto.setPublicName("Sample School");
        dto.setCompanyName("Sample School Inc.");
        dto.setCnpj("0000000000000");
        dto.setEmail("company@inc.com");

        when(userRepository.findByEmail("user@email.com"))
                .thenReturn(Optional.of(principal));

        when(companyRepository.existsByEmail(anyString())).thenReturn(false);
        when(companyRepository.existsByCnpj(anyString())).thenReturn(false);

        when(companyRepository.save(any(Company.class)))
                .thenReturn(company);

        CompanyResponseDTO response = service.create(dto);

        assertNotNull(response);
        assertEquals("Sample School", response.getPublicName());

        verify(userCompanyService).createPrincipalUserCompany(
                principal,
                company
        );
    }

    @Test
    void shouldReturnPrincipalTeacherAfterUpdate() {
        principal.setName("Principal Teacher");
        principal.setEmail("principal@email.com");
        company.setActive(true);

        when(authUserService.get()).thenReturn(principal);
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(authorizationService.getUserRole(principalId, companyId)).thenReturn(Role.PRINCIPAL);

        UpdateCompanyDTO dto = new UpdateCompanyDTO();
        dto.setPublicName("Renamed School");

        CompanyResponseDTO response = service.update(companyId, dto);

        assertEquals("Renamed School", response.getPublicName());
        assertNotNull(response.getPrincipalTeacher());
        assertEquals(principalId, response.getPrincipalTeacher().getId());
        assertEquals("Principal Teacher", response.getPrincipalTeacher().getName());
    }

    @Test
    void shouldResolveProfilePhotoUrlWithoutChangingTheEntity() {
        company.setActive(true);

        User teacher = new User();
        teacher.setId(UUID.randomUUID());
        teacher.setActive(true);
        teacher.setProfilePhoto("profile-photos/teacher.png");

        UserCompany membership = new UserCompany();
        membership.setId(UUID.randomUUID());
        membership.setUser(teacher);
        membership.setCompany(company);
        membership.setRole(Role.TEACHER);
        membership.setActive(true);

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(userCompanyRepository.findAllByCompanyIdAndActiveTrueAndRoleIn(eq(companyId), anyCollection()))
                .thenReturn(List.of(membership));
        when(storageService.getUrl("profile-photos/teacher.png"))
                .thenReturn("https://storage.example/signed-url");

        List<UserResponseDTO> response = service.getTeachersBySchoolId(companyId);

        assertEquals(1, response.size());
        assertEquals("https://storage.example/signed-url", response.get(0).getProfilePhoto());
        assertEquals("profile-photos/teacher.png", teacher.getProfilePhoto());
    }

    @Test
    void getTeachersShouldRejectUserOutsideTheCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não pertence à empresa."))
                .when(authorizationService).require(Role.STUDENT, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.getTeachersBySchoolId(companyId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(companyRepository, userCompanyRepository);
    }

    @Test
    void getStudentsShouldRejectUserOutsideTheCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não pertence à empresa."))
                .when(authorizationService).require(Role.STUDENT, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.getStudentsBySchoolId(companyId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(companyRepository, userCompanyRepository);
    }

    @Test
    void findByIdShouldRejectUserOutsideTheCompany() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não pertence à empresa."))
                .when(authorizationService).require(Role.STUDENT, companyId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.findById(companyId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(companyRepository);
    }
}
