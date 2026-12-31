package com.schoolar.lynx.service;

import com.schoolar.lynx.exception.InvalidInputException;
import com.schoolar.lynx.domain.dto.UserCompanyResponse;
import com.schoolar.lynx.domain.dto.UserResponseDTO;
import com.schoolar.lynx.domain.dto.UserUpdateRequestDTO;
import com.schoolar.lynx.domain.mapper.UserMapper;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.exception.EmailAlreadyRegisteredException;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.RailwayStorageService;
import com.schoolar.lynx.utils.MapperUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository repository;
    private final UserCompanyRepository userCompanyRepository;
    private final RailwayStorageService storageService;
    private final AuthenticatedUserService authenticatedUserService;
    private final UserCompanyService userCompanyService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final AuthService authService;

    /**
     * Só o próprio usuário ou quem divide uma instituição ativa com ele pode consultá-lo.
     * Em qualquer outro caso responde 404, para não revelar se o usuário existe.
     */
    @Transactional(readOnly = true)
    public UserResponseDTO findById(UUID id) {
        UUID loggedUserId = authenticatedUserService.getId();

        if (!loggedUserId.equals(id) && !sharesActiveCompany(loggedUserId, id)) {
            throw userNotFound();
        }

        User user = repository.findById(id)
                .filter(User::isActive)
                .orElseThrow(this::userNotFound);

        UserResponseDTO dto = MapperUtil.parseObject(user, UserResponseDTO.class);
        dto.setProfilePhoto(
                storageService.getUrl(user.getProfilePhoto())
        );
        return dto;
    }

    private boolean sharesActiveCompany(UUID loggedUserId, UUID targetUserId) {
        return userCompanyRepository.findAllByUserIdAndActiveTrue(loggedUserId)
                .stream()
                .anyMatch(uc -> userCompanyRepository
                        .findByUserIdAndCompanyIdAndActiveTrue(targetUserId, uc.getCompany().getId())
                        .isPresent());
    }

    private ResponseStatusException userNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado");
    }

    @Transactional
    public UserResponseDTO updateOwnInfo(UserUpdateRequestDTO dto, HttpServletResponse response) {
        User loggedUser = authenticatedUserService.get();

        if (dto.getName() != null && !dto.getName().isBlank()) {
            loggedUser.setName(dto.getName().trim());
        }

        if (dto.getBirth() != null) {
            loggedUser.setBirth(dto.getBirth());
        }

        boolean emailChanged = false;
        if (dto.getEmail() != null && !dto.getEmail().isBlank()) {
            String newEmail = dto.getEmail().trim();
            if (!newEmail.equals(loggedUser.getEmail())) {
                validateEmailChange(loggedUser, newEmail, dto.getCurrentPassword());
                loggedUser.setEmail(newEmail);
                emailChanged = true;
            }
        }

        User savedUser = repository.save(loggedUser);

        if (emailChanged) {
            refreshTokenService.revokeAllByUser(savedUser);
            authService.issueCredentials(savedUser, response);
            log.info("Email do usuário alterado e credenciais reemitidas. userId={}", savedUser.getId());
        }

        UserResponseDTO responseDTO = UserMapper.toResponseDTO(savedUser);
        responseDTO.setProfilePhoto(storageService.getUrl(savedUser.getProfilePhoto()));
        return responseDTO;
    }

    private void validateEmailChange(User user, String newEmail, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe a senha atual para alterar o email"
            );
        }

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Senha atual incorreta"
            );
        }

        repository.findByEmail(newEmail)
                .filter(existing -> !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw new EmailAlreadyRegisteredException();
                });
    }

    @Transactional
    public void uploadProfilePhoto(MultipartFile file) throws IOException {
        User user = authenticatedUserService.get();
        if (file == null || file.isEmpty()) {
            throw new InvalidInputException("Arquivo não informado");
        }

        String oldPhoto = user.getProfilePhoto();
        String newPhoto = storageService.upload(
                file,
                "users/" + user.getId()
        );

        user.setProfilePhoto(newPhoto);
        repository.save(user);

        if (oldPhoto != null) {
            storageService.delete(oldPhoto);
        }

        log.info(
                "Foto de perfil atualizada. userId={}, key={}",
                user.getId(),
                newPhoto
        );
    }

    @Transactional
    public void deleteOwnProfilePhoto(){
        User user = authenticatedUserService.get();

        if (user.getProfilePhoto() == null) {
            return;
        }

        log.info(
                "Foto de perfil removida. userId={}, key={}",
                user.getId(),
                user.getProfilePhoto()
        );

        storageService.delete(user.getProfilePhoto());
        user.setProfilePhoto(null);
        repository.save(user);

    }

    @Transactional(readOnly = true)
    public UserResponseDTO getOwnInfo(){
        User loggedUser = authenticatedUserService.get();
        User user = repository.findById(loggedUser.getId())
                .orElseThrow(this::userNotFound);

        List<UserCompanyResponse> companies = userCompanyService.getMyCompaniesAndRoles();

        UserResponseDTO dto = UserMapper.toResponseDTO(user);
        dto.setProfilePhoto(storageService.getUrl(user.getProfilePhoto()));
        dto.setCompanies(companies);
        return dto;
    }
}
