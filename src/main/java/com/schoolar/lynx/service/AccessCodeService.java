package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.*;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.AccessCodeMapper;
import com.schoolar.lynx.domain.model.AccessCode;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.AccessCodeRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.schoolar.lynx.domain.mapper.AccessCodeMapper.toResponse;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;


@Service
@RequiredArgsConstructor
public class AccessCodeService {
    private final AccessCodeRepository repository;
    private final CompanyAuthorizationService authorizationService;
    private final AuthenticatedUserService authUserService;
    private final UserCompanyRepository userCompanyRepository;
    private final CompanyRepository companyRepository;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String NUMBERS = "0123456789";

    @Transactional
    public AccessCodeResponseDTO create(CreateCodeDTO dto) {
        User loggedUser = authUserService.get();

        UUID companyId = userCompanyRepository
                .findByUserIdAndActiveTrue(loggedUser.getId())
                .stream()
                .filter(uc -> uc.getRole().hasPermission(Role.HEADTEACHER))
                .map(uc -> uc.getCompany().getId())
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Usuário não possui permissão para criar códigos"
                ));

        authorizationService.require(Role.HEADTEACHER, companyId);
        String code = generateUniqueCode();
        Company company = companyRepository.getReferenceById(companyId);

        AccessCode accessCode = AccessCode.builder()
                .code(code)
                .role(dto.getRole())
                .company(company)
                .active(true)
                .createdAt(Instant.now())
                .expiresAt(dto.getExpiresAt())
                .build();

        repository.save(accessCode);
        return toResponse(accessCode);
    }

    public AccessCodeResponseDTO findById(UUID accessCodeId){
        AccessCode accessCode = repository.findById(accessCodeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Código de acesso não encontrado"
                ));

        authorizationService.require(
                Role.HEADTEACHER,
                accessCode.getCompany().getId()
        );

        return toResponse(accessCode);
    }

    public List<AccessCodeResponseDTO> listAll() {
        User loggedUser = authUserService.get();
        UUID companyId = userCompanyRepository
                .findByUserIdAndActiveTrue(loggedUser.getId())
                .stream()
                .filter(uc -> uc.getRole().hasPermission(Role.HEADTEACHER))
                .map(uc -> uc.getCompany().getId())
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Usuário não possui permissão para visualizar os códigos"
                ));

        authorizationService.require(Role.HEADTEACHER, companyId);

        return repository.findAllByCompanyId(companyId)
                .stream()
                .map(AccessCodeMapper::toResponse)
                .toList();
    }

    @Transactional
    public AccessCodeResponseDTO revoke(UUID accessCodeId) {
        AccessCode accessCode = repository.findById(accessCodeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Código de acesso não encontrado"
                ));

        authorizationService.require(
                Role.HEADTEACHER,
                accessCode.getCompany().getId()
        );

        if (!accessCode.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Código de acesso já está revogado"
            );
        }

        accessCode.setActive(false);
        return toResponse(repository.save(accessCode));
    }

    //Lógica de criação de código
    private String generateCode() {
        int numberCount = 3 + RANDOM.nextInt(6);
        int letterCount = 8 - numberCount;

        List<Character> characters = new ArrayList<>();

        for (int i = 0; i < numberCount; i++) {
            characters.add(NUMBERS.charAt(RANDOM.nextInt(NUMBERS.length())));
        }

        for (int i = 0; i < letterCount; i++) {
            characters.add(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        }

        for (int i = characters.size() - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            Collections.swap(characters, i, j);
        }

        StringBuilder code = new StringBuilder(8);
        characters.forEach(code::append);
        return code.toString();
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String code = generateCode();

            if (!repository.existsByCode(code)) {
                return code;
            }
        }

        throw new IllegalStateException(
                "Não foi possível gerar um código de acesso único"
        );
    }
}
