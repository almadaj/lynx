package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.CompanyCurriculumDTO;
import com.schoolar.lynx.domain.dto.LanguageProgramDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.mapper.CompanyCurriculumMapper;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CompanyCurriculum;
import com.schoolar.lynx.domain.model.LanguageProgram;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CompanyCurriculumRepository;
import com.schoolar.lynx.repository.CompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyCurriculumService {
    private final CompanyRepository companyRepository;
    private final CompanyCurriculumRepository curriculumRepository;
    private final CompanyAuthorizationService authorizationService;
    private final AuthenticatedUserService authUserService;

    @Transactional(readOnly = true)
    public CompanyCurriculumDTO findByCompany(UUID companyId) {
        findCompany(companyId);
        // Qualquer membro da instituição pode visualizar a matriz.
        authorizationService.getRole(companyId);

        return curriculumRepository.findByCompanyId(companyId)
                .map(CompanyCurriculumMapper::toDTO)
                .orElseGet(CompanyCurriculumDTO::new);
    }

    @Transactional
    public CompanyCurriculumDTO update(UUID companyId, CompanyCurriculumDTO dto) {
        Company company = findCompany(companyId);
        requireAdminOrPrincipal(company);
        validate(dto);

        CompanyCurriculum curriculum = curriculumRepository.findByCompanyId(companyId)
                .orElseGet(() -> CompanyCurriculum.builder().company(company).build());

        syncPrograms(curriculum, dto.getLanguages());
        curriculum.getTargetAudiences().clear();
        curriculum.getTargetAudiences().addAll(dto.getTargetAudiences());

        return CompanyCurriculumMapper.toDTO(curriculumRepository.save(curriculum));
    }

    // Regras de negócio da matriz curricular (visibilidade de pacote para os testes).
    void validate(CompanyCurriculumDTO dto) {
        Set<Language> seenLanguages = EnumSet.noneOf(Language.class);

        for (LanguageProgramDTO program : dto.getLanguages()) {
            Language language = program.getLanguage();

            if (!seenLanguages.add(language)) {
                throw badRequest("O idioma " + language + " foi informado mais de uma vez");
            }

            if (program.getLevels() == null || program.getLevels().isEmpty()) {
                throw badRequest("Selecione ao menos um nível para " + language);
            }

            List<Certification> certifications = program.getCertifications() == null
                    ? List.of()
                    : program.getCertifications();

            for (Certification certification : certifications) {
                validateCertification(language, program.getLevels(), certification);
            }
        }
    }

    private void validateCertification(Language language, List<LanguageLevel> levels, Certification certification) {
        if (!certification.belongsTo(language)) {
            throw badRequest(
                    "A certificação " + certification.getDescription() + " não pertence ao idioma " + language
            );
        }

        boolean coversOfferedLevel = levels.stream().anyMatch(certification::covers);
        if (!coversOfferedLevel) {
            throw badRequest(
                    "A certificação " + certification.getDescription() + " abrange os níveis "
                            + certification.getMinLevel() + " a " + certification.getMaxLevel()
                            + ", mas nenhum deles é ofertado em " + language
            );
        }
    }

    // Atualiza os programas existentes no lugar em vez de recriá-los: o Hibernate executa
    // INSERTs antes de DELETEs no flush, o que violaria o unique (curriculum_id, language).
    private void syncPrograms(CompanyCurriculum curriculum, List<LanguageProgramDTO> programs) {
        Map<Language, LanguageProgramDTO> requested = programs.stream()
                .collect(Collectors.toMap(LanguageProgramDTO::getLanguage, Function.identity()));

        curriculum.getPrograms().removeIf(program -> !requested.containsKey(program.getLanguage()));

        Map<Language, LanguageProgram> existing = curriculum.getPrograms().stream()
                .collect(Collectors.toMap(LanguageProgram::getLanguage, Function.identity()));

        for (LanguageProgramDTO dto : programs) {
            LanguageProgram program = existing.get(dto.getLanguage());

            if (program == null) {
                program = LanguageProgram.builder()
                        .curriculum(curriculum)
                        .language(dto.getLanguage())
                        .build();
                curriculum.getPrograms().add(program);
            }

            program.getLevels().clear();
            program.getLevels().addAll(dto.getLevels());
            program.getCertifications().clear();
            if (dto.getCertifications() != null) {
                program.getCertifications().addAll(dto.getCertifications());
            }
        }
    }

    private void requireAdminOrPrincipal(Company company) {
        User loggedUser = authUserService.get();

        boolean isPrincipal = company.getPrincipalTeacher() != null
                && company.getPrincipalTeacher().getId().equals(loggedUser.getId());

        if (isPrincipal) {
            return;
        }

        boolean isAdmin = authorizationService.getUserRole(loggedUser.getId(), company.getId()) == Role.ADMIN;
        if (!isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Apenas administradores ou o diretor podem alterar a matriz curricular"
            );
        }
    }

    private Company findCompany(UUID companyId) {
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Empresa não encontrada"
                ));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
