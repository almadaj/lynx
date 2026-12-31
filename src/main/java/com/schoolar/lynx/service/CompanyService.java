package com.schoolar.lynx.service;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;

import com.schoolar.lynx.domain.dto.RegisterCompanySocialNetworkDTO;
import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.UserMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.domain.model.CompanySocialNetwork;
import com.schoolar.lynx.domain.model.SocialNetwork;
import com.schoolar.lynx.repository.SocialNetworkRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.repository.UserRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import com.schoolar.lynx.security.UserDetailsImpl;
import com.schoolar.lynx.storage.StorageService;
import com.schoolar.lynx.utils.MapperUtil;
import com.schoolar.lynx.utils.validations.socialNetwork.SocialNetworkUrlValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CompanyService {
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final AuthenticatedUserService authUserService;
    private final CompanyAuthorizationService authorizationService;
    private final UserCompanyRepository userCompanyRepository;
    private final UserCompanyService userCompanyService;
    private final StorageService storageService;
    private final SocialNetworkRepository socialNetworkRepository;
    private final SocialNetworkUrlValidator socialNetworkUrlValidator;


    @Transactional
    public CompanyResponseDTO create(RegisterCompanyDTO dto) {

        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        UserDetailsImpl userDetails =
                (UserDetailsImpl) authentication.getPrincipal();

        User principal = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (companyRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email já cadastrado"
            );
        }

        if (companyRepository.existsByCnpj(dto.getCnpj())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CNPJ já cadastrado"
            );
        }

        if (dto.getSocialNetworks() != null) {
            Set<UUID> socialNetworkIds = new HashSet<>();

            for (RegisterCompanySocialNetworkDTO socialDTO : dto.getSocialNetworks()) {
                if (!socialNetworkIds.add(socialDTO.getSocialNetworkId())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Rede social informada mais de uma vez"
                    );
                }
            }
        }

        Company company = Company.builder()
                .publicName(dto.getPublicName())
                .companyName(dto.getCompanyName())
                .email(dto.getEmail())
                .phone(dto.getPhone())
                .cnpj(dto.getCnpj())
                .address(dto.getAddress())
                .hasOnlineClass(dto.isHasOnlineClass())
                .isActive(true)
                .principalTeacher(principal)
                .build();

        if (dto.getSocialNetworks() != null) {
            List<CompanySocialNetwork> socialNetworks =
                    dto.getSocialNetworks().stream()
                            .map(socialDTO -> {
                                SocialNetwork socialNetwork =
                                        socialNetworkRepository.findById(
                                                socialDTO.getSocialNetworkId()
                                        ).orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Rede social não encontrada"
                                        ));

                                if (!socialNetworkUrlValidator.isValid(
                                        socialNetwork.getName(),
                                        socialDTO.getUrl()
                                )) {
                                    throw new ResponseStatusException(
                                            HttpStatus.BAD_REQUEST,
                                            "A URL não corresponde à rede social selecionada"
                                    );
                                }

                                return CompanySocialNetwork.builder()
                                        .company(company)
                                        .socialNetwork(socialNetwork)
                                        .url(socialDTO.getUrl())
                                        .build();
                            })
                            .toList();
            company.setSocialNetworks(socialNetworks);
        }

        Company savedCompany = companyRepository.save(company);
        userCompanyService.createPrincipalUserCompany(principal, savedCompany);
        return MapperUtil.parseObject(savedCompany, CompanyResponseDTO.class);
    }

    public CompanyResponseDTO findActiveInactiveById(UUID id){
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        CompanyResponseDTO dto = new CompanyResponseDTO();
        dto.setId(company.getId());
        dto.setPublicName(company.getPublicName());
        dto.setCompanyName(company.getCompanyName());
        dto.setEmail(company.getEmail());
        dto.setPhone(company.getPhone());
        dto.setCnpj(company.getCnpj());
        dto.setAddress(company.getAddress());
        dto.setHasOnlineClass(company.isHasOnlineClass());
        dto.setActive(company.isActive());

        if (company.getPrincipalTeacher() != null) {
            dto.setPrincipalTeacher(toPrincipalTeacherDTO(company.getPrincipalTeacher()));
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public CompanyResponseDTO findById(UUID id) {
        authorizationService.require(Role.STUDENT, id);

        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        if (!company.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Empresa está inativa"
            );
        }

        CompanyResponseDTO dto = new CompanyResponseDTO();

        dto.setId(company.getId());
        dto.setPublicName(company.getPublicName());
        dto.setCompanyName(company.getCompanyName());
        dto.setEmail(company.getEmail());
        dto.setPhone(company.getPhone());
        dto.setCnpj(company.getCnpj());
        dto.setAddress(company.getAddress());
        dto.setHasOnlineClass(company.isHasOnlineClass());
        dto.setActive(company.isActive());

        if (company.getPrincipalTeacher() != null) {
            dto.setPrincipalTeacher(toPrincipalTeacherDTO(company.getPrincipalTeacher()));
        }

        List<CompanySocialNetworkResponseDTO> socials =
                company.getSocialNetworks()
                        .stream()
                        .map(s -> {
                            CompanySocialNetworkResponseDTO dtoSocial =
                                    new CompanySocialNetworkResponseDTO();

                            dtoSocial.setId(s.getId());
                            dtoSocial.setSocialNetworkId(s.getSocialNetwork().getId());
                            dtoSocial.setName(s.getSocialNetwork().getName());
                            dtoSocial.setIcon(s.getSocialNetwork().getIcon());
                            dtoSocial.setUrl(s.getUrl());

                            return dtoSocial;
                        })
                        .toList();

        dto.setSocialNetworks(socials);
        return dto;
    }

    public void deleteById(UUID id){
        User loggedUser = authUserService.get();

        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        if (!company.getPrincipalTeacher().getId().equals(loggedUser.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Apenas o professor principal pode alterar esta empresa"
            );
        }

        if (!company.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Empresa já está inativa"
            );
        }
        company.setActive(false);
        companyRepository.save(company);
    }

    @Transactional
    public CompanyResponseDTO update(UUID id, UpdateCompanyDTO dto) {
        User loggedUser = authUserService.get();
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        boolean isAdmin = authorizationService.getUserRole(
                loggedUser.getId(),
                company.getId()
        ) == Role.ADMIN;


        boolean isPrincipal = company.getPrincipalTeacher()
                .getId()
                .equals(loggedUser.getId());

        if (!isAdmin && !isPrincipal) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Apenas administradores ou o diretor podem alterar esta empresa"
            );
        }

        if (dto.getEmail() != null &&
                !dto.getEmail().equals(company.getEmail()) &&
                companyRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email já cadastrado"
            );
        }

        if (dto.getCnpj() != null &&
                !dto.getCnpj().equals(company.getCnpj()) &&
                companyRepository.existsByCnpj(dto.getCnpj())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CNPJ já cadastrado"
            );
        }

        if (dto.getPublicName() != null)
            company.setPublicName(dto.getPublicName());

        if (dto.getCompanyName() != null)
            company.setCompanyName(dto.getCompanyName());

        if (dto.getEmail() != null)
            company.setEmail(dto.getEmail());

        if (dto.getPhone() != null)
            company.setPhone(dto.getPhone());

        if (dto.getCnpj() != null)
            company.setCnpj(dto.getCnpj());

        if (dto.getAddress() != null)
            company.setAddress(dto.getAddress());

        company.setHasOnlineClass(dto.isHasOnlineClass());

        CompanyResponseDTO savedCompany = findActiveInactiveById(id);
        return savedCompany;
    }

    @Transactional(readOnly = true)
    public List<UserResponseDTO> getTeachersBySchoolId(UUID companyId) {
        authorizationService.require(Role.STUDENT, companyId);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        if (!company.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Empresa está inativa"
            );
        }

        return userCompanyRepository
                .findAllByCompanyIdAndActiveTrueAndRoleIn(
                        companyId,
                        List.of(Role.TEACHER, Role.HEADTEACHER, Role.PRINCIPAL)
                )
                .stream()
                .filter(uc -> uc.getUser().isActive())
                .map(uc -> {

                    User user = uc.getUser();

                    UserResponseDTO dto = UserMapper.toResponseDTO(user);

                    if (user.getProfilePhoto() != null) {
                        dto.setProfilePhoto(storageService.getUrl(user.getProfilePhoto()));
                    }

                    dto.setCompanies(List.of(
                            new UserCompanyResponse(
                                    uc.getId(),
                                    uc.getCompany().getId(),
                                    uc.getCompany().getCompanyName(),
                                    uc.getCompany().getPublicName(),
                                    uc.getActive(),
                                    uc.getRole()
                            )
                    ));

                    return dto;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponseDTO> getStudentsBySchoolId(UUID companyId) {
        authorizationService.require(Role.STUDENT, companyId);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));

        if (!company.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Empresa está inativa"
            );
        }

        return userCompanyRepository
                .findAllByCompanyIdAndActiveTrueAndRoleIn(
                        companyId,
                        List.of(Role.STUDENT)
                )
                .stream()
                .filter(uc -> uc.getUser().isActive())
                .map(uc -> {

                    User user = uc.getUser();

                    UserResponseDTO dto = UserMapper.toResponseDTO(user);

                    if (user.getProfilePhoto() != null) {
                        dto.setProfilePhoto(storageService.getUrl(user.getProfilePhoto()));
                    }

                    dto.setCompanies(List.of(
                            new UserCompanyResponse(
                                    uc.getId(),
                                    uc.getCompany().getId(),
                                    uc.getCompany().getCompanyName(),
                                    uc.getCompany().getPublicName(),
                                    uc.getActive(),
                                    uc.getRole()
                            )
                    ));

                    return dto;
                })
                .toList();
    }

    private UserResponseDTO toPrincipalTeacherDTO(User principalTeacher) {
        UserResponseDTO teacherDTO = new UserResponseDTO();
        teacherDTO.setId(principalTeacher.getId());
        teacherDTO.setName(principalTeacher.getName());
        teacherDTO.setEmail(principalTeacher.getEmail());
        teacherDTO.setBirth(principalTeacher.getBirth());
        teacherDTO.setActive(principalTeacher.isActive());
        return teacherDTO;
    }
}
