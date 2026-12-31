package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.UserResponseDTO;
import com.schoolar.lynx.domain.dto.UserUpdateRequestDTO;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.exception.EmailAlreadyRegisteredException;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.RailwayStorageService;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private RailwayStorageService storageService;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private UserRepository repository;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuthService authService;

    @Mock
    private UserCompanyService userCompanyService;

    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private UserService service;

    private UUID userId;
    private User user;

    @BeforeEach
    void setup() {
        userId = UUID.randomUUID();

        user = new User();
        user.setId(userId);
        user.setName("John");
        user.setEmail("john@email.com");
        user.setActive(true);
        user.setPassword("hashed-password");
    }

    // ===============================
    // findById - sucesso
    // ===============================
    @Test
    void shouldReturnUserWhenFound() {
        when(authenticatedUserService.getId()).thenReturn(userId);
        when(repository.findById(userId)).thenReturn(Optional.of(user));

        UserResponseDTO response = service.findById(userId);

        assertNotNull(response);
        verify(repository, times(1)).findById(userId);
    }

    // ===============================
    // findById - usuário inexistente
    // ===============================
    @Test
    void shouldThrow404WhenUserNotFound() {
        when(authenticatedUserService.getId()).thenReturn(userId);
        when(repository.findById(userId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.findById(userId)
        );

        Assertions.assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        Assertions.assertEquals("Usuário não encontrado", exception.getReason());
    }


    // ===============================
    // findById - usuário inativo
    // ===============================
    @Test
    void shouldThrow404WhenUserInactive() {
        user.setActive(false);

        when(authenticatedUserService.getId()).thenReturn(userId);
        when(repository.findById(userId)).thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.findById(userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Usuário não encontrado", exception.getReason());
    }

    // ===============================
    // findById - outro usuário sem instituição em comum
    // ===============================
    @Test
    void shouldHideUserWhoSharesNoCompany() {
        UUID loggedUserId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(loggedUserId))
                .thenReturn(List.of(activeMembership(companyId)));
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(userId, companyId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.findById(userId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(repository, never()).findById(any());
    }

    // ===============================
    // findById - outro usuário da mesma instituição
    // ===============================
    @Test
    void shouldReturnUserFromSameCompany() {
        UUID loggedUserId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        when(authenticatedUserService.getId()).thenReturn(loggedUserId);
        when(userCompanyRepository.findAllByUserIdAndActiveTrue(loggedUserId))
                .thenReturn(List.of(activeMembership(companyId)));
        when(userCompanyRepository.findByUserIdAndCompanyIdAndActiveTrue(userId, companyId))
                .thenReturn(Optional.of(activeMembership(companyId)));
        when(repository.findById(userId)).thenReturn(Optional.of(user));

        UserResponseDTO response = service.findById(userId);

        assertEquals(userId, response.getId());
    }

    // ===============================
    // deleteOwnProfilePhoto - remove a foto do usuário logado
    // ===============================
    @Test
    void shouldDeleteOwnProfilePhoto() {
        user.setProfilePhoto("users/john.png");
        when(authenticatedUserService.get()).thenReturn(user);

        service.deleteOwnProfilePhoto();

        verify(storageService).delete("users/john.png");
        assertNull(user.getProfilePhoto());
        verify(repository).save(user);
    }

    @Test
    void shouldIgnoreDeleteWhenThereIsNoProfilePhoto() {
        when(authenticatedUserService.get()).thenReturn(user);

        service.deleteOwnProfilePhoto();

        verifyNoInteractions(storageService);
        verify(repository, never()).save(any());
    }

    private UserCompany activeMembership(UUID companyId) {
        Company company = new Company();
        company.setId(companyId);

        UserCompany userCompany = new UserCompany();
        userCompany.setCompany(company);
        userCompany.setActive(true);
        return userCompany;
    }

    // ===============================
    // updateOwnInfo - altera nome e nascimento sem mexer nas credenciais
    // ===============================
    @Test
    void shouldUpdateNameAndBirthWithoutReissuingCredentials() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setName("  John Doe  ");
        dto.setBirth(LocalDate.of(2000, 1, 1));

        when(authenticatedUserService.get()).thenReturn(user);
        when(repository.save(user)).thenReturn(user);

        UserResponseDTO result = service.updateOwnInfo(dto, response);

        assertEquals("John Doe", result.getName());
        assertEquals(LocalDate.of(2000, 1, 1), result.getBirth());
        assertEquals("john@email.com", result.getEmail());
        verifyNoInteractions(refreshTokenService, authService, passwordEncoder);
    }

    // ===============================
    // updateOwnInfo - campos nulos não apagam dados existentes
    // ===============================
    @Test
    void shouldKeepExistingValuesWhenFieldsAreNull() {
        user.setBirth(LocalDate.of(1990, 5, 10));
        when(authenticatedUserService.get()).thenReturn(user);
        when(repository.save(user)).thenReturn(user);

        UserResponseDTO result = service.updateOwnInfo(new UserUpdateRequestDTO(), response);

        assertEquals("John", result.getName());
        assertEquals(LocalDate.of(1990, 5, 10), result.getBirth());
        assertEquals("john@email.com", result.getEmail());
    }

    // ===============================
    // updateOwnInfo - troca de email reemite credenciais
    // ===============================
    @Test
    void shouldReissueCredentialsWhenEmailChanges() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setEmail("new@email.com");
        dto.setCurrentPassword("secret");

        when(authenticatedUserService.get()).thenReturn(user);
        when(passwordEncoder.matches("secret", "hashed-password")).thenReturn(true);
        when(repository.findByEmail("new@email.com")).thenReturn(Optional.empty());
        when(repository.save(user)).thenReturn(user);

        UserResponseDTO result = service.updateOwnInfo(dto, response);

        assertEquals("new@email.com", result.getEmail());
        verify(refreshTokenService).revokeAllByUser(user);
        verify(authService).issueCredentials(user, response);
    }

    // ===============================
    // updateOwnInfo - troca de email sem senha atual
    // ===============================
    @Test
    void shouldRequireCurrentPasswordToChangeEmail() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setEmail("new@email.com");

        when(authenticatedUserService.get()).thenReturn(user);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updateOwnInfo(dto, response)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(refreshTokenService, authService);
    }

    // ===============================
    // updateOwnInfo - troca de email com senha incorreta
    // ===============================
    @Test
    void shouldRejectEmailChangeWithWrongPassword() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setEmail("new@email.com");
        dto.setCurrentPassword("wrong");

        when(authenticatedUserService.get()).thenReturn(user);
        when(passwordEncoder.matches("wrong", "hashed-password")).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updateOwnInfo(dto, response)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        assertEquals("john@email.com", user.getEmail());
        verify(repository, never()).save(any());
        verifyNoInteractions(refreshTokenService, authService);
    }

    // ===============================
    // updateOwnInfo - email já cadastrado por outro usuário
    // ===============================
    @Test
    void shouldRejectEmailAlreadyRegistered() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setEmail("taken@email.com");
        dto.setCurrentPassword("secret");

        User other = new User();
        other.setId(UUID.randomUUID());
        other.setEmail("taken@email.com");

        when(authenticatedUserService.get()).thenReturn(user);
        when(passwordEncoder.matches("secret", "hashed-password")).thenReturn(true);
        when(repository.findByEmail("taken@email.com")).thenReturn(Optional.of(other));

        assertThrows(
                EmailAlreadyRegisteredException.class,
                () -> service.updateOwnInfo(dto, response)
        );

        assertEquals("john@email.com", user.getEmail());
        verify(repository, never()).save(any());
        verifyNoInteractions(refreshTokenService, authService);
    }

    // ===============================
    // updateOwnInfo - mesmo email não exige senha nem reemite credenciais
    // ===============================
    @Test
    void shouldNotTreatSameEmailAsChange() {
        UserUpdateRequestDTO dto = new UserUpdateRequestDTO();
        dto.setEmail("john@email.com");

        when(authenticatedUserService.get()).thenReturn(user);
        when(repository.save(user)).thenReturn(user);

        service.updateOwnInfo(dto, response);

        verifyNoInteractions(refreshTokenService, authService, passwordEncoder);
    }

    @Test
    void getOwnInfoShouldResolveProfilePhotoUrlWithoutChangingTheEntity() {
        user.setProfilePhoto("profile-photos/john.png");

        when(authenticatedUserService.get()).thenReturn(user);
        when(repository.findById(userId)).thenReturn(Optional.of(user));
        when(storageService.getUrl("profile-photos/john.png"))
                .thenReturn("https://storage.example/signed-url");
        when(userCompanyService.getMyCompaniesAndRoles()).thenReturn(List.of());

        UserResponseDTO response = service.getOwnInfo();

        assertEquals("https://storage.example/signed-url", response.getProfilePhoto());
        assertEquals("profile-photos/john.png", user.getProfilePhoto());
    }
}
