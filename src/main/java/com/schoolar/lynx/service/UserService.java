package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.UserCompanyResponse;
import com.schoolar.lynx.domain.dto.UserResponseDTO;
import com.schoolar.lynx.domain.dto.UserUpdateRequestDTO;
import com.schoolar.lynx.domain.mapper.UserMapper;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.exception.EmailAlreadyRegisteredException;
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
    private final RailwayStorageService storageService;
    private final AuthenticatedUserService authenticatedUserService;
    private final UserCompanyService userCompanyService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final AuthService authService;

    public UserResponseDTO findById(UUID id) {
        User loggedUser = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (!loggedUser.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Usuário não encontrado"
            );
        }

        UserResponseDTO dto = MapperUtil.parseObject(loggedUser, UserResponseDTO.class);
        dto.setProfilePhoto(
                storageService.getUrl(loggedUser.getProfilePhoto())
        );
        return dto;
    }

    public UserResponseDTO findByEmail(String email) {
        User user = repository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (!user.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Usuário não encontrado"
            );
        }

        UserResponseDTO dto = MapperUtil.parseObject(user, UserResponseDTO.class);
        dto.setProfilePhoto(
                storageService.getUrl(user.getProfilePhoto())
        );
        return dto;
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

    public void deleteById(UUID id){
        var user = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        user.setActive(false);
        repository.save(user);
    }

    @Transactional
    public void uploadProfilePhoto(MultipartFile file) throws IOException {
        User user = authenticatedUserService.get();
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Arquivo não informado");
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
    public void deleteProfilePhoto(UUID userId){
        User user = repository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        User loggedUser = authenticatedUserService.get();

        if (!loggedUser.getId().equals(user.getId())){
            throw new RuntimeException("Somente é alterar foto a própria foto de usuário");
        }

        if (user.getProfilePhoto() == null) {
            return;
        }

        log.info(
                "Foto de perfil removida. userId={}, key={}",
                userId,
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
                .orElseThrow(()-> new RuntimeException("Usuário não encontrado"));

        List<UserCompanyResponse> companies = userCompanyService.getMyCompaniesAndRoles();

        UserResponseDTO dto = UserMapper.toResponseDTO(user);
        dto.setProfilePhoto(storageService.getUrl(user.getProfilePhoto()));
        dto.setCompanies(companies);
        return dto;
    }
}
