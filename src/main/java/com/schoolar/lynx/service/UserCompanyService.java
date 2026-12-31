package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.AccessCodeRole;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.event.userCompany.UserJoinedCompanyEvent;
import com.schoolar.lynx.domain.mapper.UserCompanyMapper;
import com.schoolar.lynx.domain.mapper.UserMapper;
import com.schoolar.lynx.domain.model.AccessCode;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.UserCompany;
import com.schoolar.lynx.notification.messaging.producer.UserJoinedCompanyProducer;
import com.schoolar.lynx.repository.AccessCodeRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.storage.StorageService;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserCompanyService {
    private final AuthenticatedUserService authUserService;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final CompanyAuthorizationService authorizationService;
    private final StorageService storageService;
    private final UserCompanyMapper userCompanyMapper;
    private final AccessCodeRepository accessCodeRepository;
    private final UserJoinedCompanyProducer userJoinedCompanyProducer;

    @Transactional(readOnly = true)
    public List<UserCompanyResponse> getMyCompaniesAndRoles() {
        User loggedUser = authUserService.get();

        return userCompanyRepository.findAllByUserId(loggedUser.getId())
                .stream()
                .map(userCompany -> UserCompanyResponse.builder()
                        .companyId(userCompany.getCompany().getId())
                        .companyName(userCompany.getCompany().getCompanyName())
                        .publicName(userCompany.getCompany().getPublicName())
                        .role(userCompany.getRole())
                        .build())
                .toList();
    }

//    @Transactional
//    public UserCompanyResponse addTeacherToCompany(UUID companyId, AddNewMemberDTO dto) {
//        authorizationService.require(Role.HEADTEACHER, companyId);
//
//        Company company = companyRepository.findById(companyId)
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Empresa não encontrada"
//                ));
//        User user = userRepository.findByEmail(dto.getEmail())
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Usuário não encontrado"
//                ));
//
//        if (dto.getRole() == Role.ADMIN || dto.getRole() == Role.PRINCIPAL ) {
//            throw new IllegalArgumentException("Papel administrativo inválido.");
//        }
//
//        Optional<UserCompany> existingUserCompany =
//                userCompanyRepository.findByUserIdAndCompanyId(user.getId(), companyId);
//
//        if (existingUserCompany.isPresent()) {
//            UserCompany userCompany = existingUserCompany.get();
//
//            if (userCompany.getActive()) {
//                throw new ResponseStatusException(
//                        HttpStatus.CONFLICT,
//                        "Usuário já pertence a esta empresa."
//                );
//            }
//
//            userCompany.setActive(true);
//            userCompany.setRole(dto.getRole());
//
//            UserCompany saved = userCompanyRepository.save(userCompany);
//            return userCompanyMapper.toResponse(saved);
//        }
//
//        validateUserHasNoOtherCompany(user.getId(), companyId);
//
//        UserCompany userCompany = new UserCompany();
//        userCompany.setCompany(company);
//        userCompany.setUser(user);
//        userCompany.setRole(dto.getRole());
//
//        UserCompany saved = userCompanyRepository.save(userCompany);
//
//        return userCompanyMapper.toResponse(saved);
//    }
//
//    @Transactional
//    public UserCompanyResponse addStudentToCompany(UUID companyId, String email) {
//        authorizationService.require(Role.HEADTEACHER, companyId);
//
//        Company company = companyRepository.findById(companyId)
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Empresa não encontrada"
//                ));
//        User user = userRepository.findByEmail(email)
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Usuário não encontrado"
//                ));
//
//        Optional<UserCompany> existingUserCompany =
//                userCompanyRepository.findByUserIdAndCompanyId(user.getId(), companyId);
//
//        if (existingUserCompany.isPresent()) {
//            UserCompany userCompany = existingUserCompany.get();
//
//            if (userCompany.getActive()) {
//                throw new ResponseStatusException(
//                        HttpStatus.CONFLICT,
//                        "Usuário já pertence a esta empresa."
//                );
//            }
//
//            userCompany.setActive(true);
//            userCompany.setRole(Role.STUDENT);
//
//            UserCompany saved = userCompanyRepository.save(userCompany);
//            return userCompanyMapper.toResponse(saved);
//        }
//
//        validateUserHasNoOtherCompany(user.getId(), companyId);
//
//        UserCompany userCompany = new UserCompany();
//        userCompany.setCompany(company);
//        userCompany.setUser(user);
//        userCompany.setRole(Role.STUDENT);
//
//        UserCompany saved = userCompanyRepository.save(userCompany);
//        return userCompanyMapper.toResponse(saved);
//    }

    @Transactional
    public UserCompanyResponse createPrincipalUserCompany(User user, Company company) {
        Optional<UserCompany> existing =
                userCompanyRepository.findByUserIdAndCompanyId(user.getId(), company.getId());

        if (existing.isPresent()) {
            UserCompany userCompany = existing.get();

            userCompany.setActive(true);
            userCompany.setRole(Role.PRINCIPAL);

            UserCompany saved = userCompanyRepository.save(userCompany);
            return userCompanyMapper.toResponse(saved);
        }

        validateUserHasNoOtherCompany(user.getId(), company.getId());

        UserCompany userCompany = new UserCompany();
        userCompany.setUser(user);
        userCompany.setCompany(company);
        userCompany.setRole(Role.PRINCIPAL);

        UserCompany saved = userCompanyRepository.save(userCompany);

        return userCompanyMapper.toResponse(saved);
    }

    @Transactional
    public UserCompanyResponse promoteToNewRole(UUID companyId, PromoteUserDTO dto) {
        authorizationService.require(Role.HEADTEACHER, companyId);
        User loggedUser = authUserService.get();
        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Instituição não encontrado"
                ));

        if (company.getPrincipalTeacher().getId().equals(user.getId())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível alterar papel do fundador da instituição"
            );
        }

        if (user.getId().equals(loggedUser.getId())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível alterar o próprio papel"
            );
        }

        UserCompany userCompany = userCompanyRepository
                .findByUserIdAndCompanyId(user.getId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não pertence a esta instituição."
                ));

        if (!userCompany.getActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Usuário está inativo na instituição."
            );
        }

        if (userCompany.getRole() == dto.getRole()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Usuário já possui esse papel."
            );
        }

        if (dto.getRole() == Role.ADMIN
                || dto.getRole() == Role.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cargo inválido para promoção."
            );
        }

        Role loggedRole = authorizationService.getRole(companyId);
        requireOutranks(loggedRole, userCompany.getRole());

        if (!loggedRole.outranks(dto.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Só é possível atribuir cargos abaixo do seu."
            );
        }

        userCompany.setRole(dto.getRole());
        UserCompany saved = userCompanyRepository.save(userCompany);
        return userCompanyMapper.toResponse(saved);
    }

    @Transactional
    public UserCompanyResponse addMemberByCode(String accessCode) {
        User loggedUser = authUserService.get();

        AccessCode ac = accessCodeRepository.findByCodeAndActiveTrue(accessCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Código de acesso não encontrado"
                ));

        if (ac.getExpiresAt() != null && !ac.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Este código de acesso expirou"
            );
        }

        Company company = companyRepository.findById(ac.getCompany().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Instituição não encontrada"
                ));

        Optional<UserCompany> existingUserCompany =
                userCompanyRepository.findByUserIdAndCompanyId(
                        loggedUser.getId(),
                        company.getId()
                );

        Role role = toRole(ac.getRole());
        UserCompany userCompany;
        if (existingUserCompany.isPresent()) {
            userCompany = existingUserCompany.get();

            if (userCompany.getActive()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Usuário já pertence a esta instituição."
                );
            }

            userCompany.setActive(true);
            userCompany.setRole(role);

        } else {
            userCompany = new UserCompany();
            userCompany.setUser(loggedUser);
            userCompany.setCompany(company);
            userCompany.setRole(role);
            userCompany.setActive(true);
        }

        UserCompany saved = userCompanyRepository.save(userCompany);
        userJoinedCompanyProducer.publish(
                new UserJoinedCompanyEvent(
                        loggedUser.getId(),
                        company.getId()
                )
        );
        return userCompanyMapper.toResponse(saved);
    }

    @Transactional
    public UserCompanyResponse changeUserStatus(UUID companyId, ChangeUserStatusDTO dto) {
        authorizationService.require(Role.HEADTEACHER, companyId);
        User loggedUser = authUserService.get();
        UserCompany uc = userCompanyRepository.findByIdAndCompanyId(dto.getUserCompanyId(), companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Instituição não encontrado"
                ));

        if (company.getPrincipalTeacher().getId().equals(uc.getUser().getId())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível alterar status do fundador da instituição"
            );
        }

        if (uc.getUser().getId().equals(loggedUser.getId())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível alterar o próprio status"
            );
        }

        requireOutranks(authorizationService.getRole(companyId), uc.getRole());

        uc.setActive(dto.isStatus());

        UserCompany saved = userCompanyRepository.save(uc);
        return userCompanyMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public UserResponseDTO getMemberById(UUID companyId, UUID userCompanyId) {
        authorizationService.require(Role.TEACHER, companyId);

        UserCompany userCompany = userCompanyRepository
                .findByIdAndCompanyId(userCompanyId, companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Membro não encontrado nesta empresa"
                ));

        User user = userCompany.getUser();

        if (!user.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Usuário está inativo"
            );
        }

        UserResponseDTO dto = UserMapper.toResponseDTO(user);

        if (user.getProfilePhoto() != null) {
            dto.setProfilePhoto(storageService.getUrl(user.getProfilePhoto()));
        }

        dto.setCompanies(List.of(
                new UserCompanyResponse(
                        userCompany.getId(),
                        userCompany.getCompany().getId(),
                        userCompany.getCompany().getCompanyName(),
                        userCompany.getCompany().getPublicName(),
                        userCompany.getActive(),
                        userCompany.getRole()
                )
        ));

        return dto;
    }

    private void validateUserHasNoOtherCompany(UUID userId, UUID companyId) {
        Optional<UserCompany> existing =
                userCompanyRepository.findByUserIdAndCompanyId(userId, companyId);

        if (existing.isPresent()) {
            return;
        }

        if (userCompanyRepository.existsByUserId(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este usuário já está vinculado a outra instituição."
            );
        }
    }

    /**
     * Só é possível alterar membros com cargo estritamente abaixo do próprio.
     */
    private void requireOutranks(Role loggedRole, Role targetRole) {
        if (!loggedRole.outranks(targetRole)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Não é possível alterar membros com cargo igual ou superior ao seu."
            );
        }
    }

    private Role toRole(AccessCodeRole accessCodeRole) {
        return switch (accessCodeRole) {
            case STUDENT -> Role.STUDENT;
            case TEACHER -> Role.TEACHER;
        };
    }
}
