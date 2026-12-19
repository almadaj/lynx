package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.CompanyCurriculumDTO;
import com.schoolar.lynx.domain.dto.LanguageProgramDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.enums.TargetAudience;
import com.schoolar.lynx.domain.model.Company;
import com.schoolar.lynx.domain.model.CompanyCurriculum;
import com.schoolar.lynx.domain.model.LanguageProgram;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CompanyCurriculumRepository;
import com.schoolar.lynx.repository.CompanyRepository;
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
class CompanyCurriculumServiceTest {
    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyCurriculumRepository curriculumRepository;

    @Mock
    private CompanyAuthorizationService authorizationService;

    @Mock
    private AuthenticatedUserService authUserService;

    @InjectMocks
    private CompanyCurriculumService service;

    private UUID companyId;
    private Company company;
    private User principal;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();

        principal = new User();
        principal.setId(UUID.randomUUID());

        company = new Company();
        company.setId(companyId);
        company.setPrincipalTeacher(principal);
    }

    private CompanyCurriculumDTO curriculum(LanguageProgramDTO... programs) {
        return new CompanyCurriculumDTO(List.of(programs), List.of(TargetAudience.ADULTS));
    }

    private LanguageProgramDTO program(Language language, List<LanguageLevel> levels, List<Certification> certifications) {
        return new LanguageProgramDTO(language, levels, certifications);
    }

    @Test
    void certificationShouldKnowItsLanguageAndLevels() {
        assertTrue(Certification.DALF.belongsTo(Language.FRENCH));
        assertFalse(Certification.DALF.belongsTo(Language.ENGLISH));
        assertTrue(Certification.DALF.covers(LanguageLevel.C1));
        assertFalse(Certification.DALF.covers(LanguageLevel.B2));
        assertTrue(Certification.DELF.covers(LanguageLevel.B2));
        assertTrue(Certification.TCF.belongsTo(Language.FRENCH));
        assertTrue(Certification.TOEIC.belongsTo(Language.ENGLISH));
        assertFalse(Certification.TOEIC.covers(LanguageLevel.A2));
    }

    @Test
    void shouldAcceptValidCurriculum() {
        CompanyCurriculumDTO dto = curriculum(program(
                Language.FRENCH,
                List.of(LanguageLevel.A2, LanguageLevel.B1, LanguageLevel.C1),
                List.of(Certification.DELF, Certification.DALF)
        ));

        assertDoesNotThrow(() -> service.validate(dto));
    }

    @Test
    void shouldRejectCertificationFromAnotherLanguage() {
        CompanyCurriculumDTO dto = curriculum(program(
                Language.FRENCH, List.of(LanguageLevel.B1), List.of(Certification.TOEFL)
        ));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.validate(dto));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void shouldRejectCertificationOutsideOfferedLevels() {
        CompanyCurriculumDTO dto = curriculum(program(
                Language.FRENCH, List.of(LanguageLevel.A1, LanguageLevel.A2), List.of(Certification.DALF)
        ));

        assertThrows(ResponseStatusException.class, () -> service.validate(dto));
    }

    @Test
    void shouldRejectDuplicatedLanguage() {
        CompanyCurriculumDTO dto = curriculum(
                program(Language.ENGLISH, List.of(LanguageLevel.B1), List.of()),
                program(Language.ENGLISH, List.of(LanguageLevel.B2), List.of())
        );

        assertThrows(ResponseStatusException.class, () -> service.validate(dto));
    }

    @Test
    void shouldRejectLanguageWithoutLevels() {
        CompanyCurriculumDTO dto = curriculum(program(Language.SPANISH, List.of(), List.of()));

        assertThrows(ResponseStatusException.class, () -> service.validate(dto));
    }

    @Test
    void shouldForbidUpdateWhenUserIsNotPrincipalOrAdmin() {
        User teacher = new User();
        teacher.setId(UUID.randomUUID());

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(authUserService.get()).thenReturn(teacher);
        when(authorizationService.getUserRole(teacher.getId(), companyId)).thenReturn(Role.TEACHER);

        CompanyCurriculumDTO dto = curriculum(program(Language.ENGLISH, List.of(LanguageLevel.B1), List.of()));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.update(companyId, dto));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(curriculumRepository, never()).save(any());
    }

    @Test
    void shouldUpdateExistingProgramsInPlaceAndRemoveMissingOnes() {
        CompanyCurriculum existing = CompanyCurriculum.builder().company(company).build();
        LanguageProgram french = LanguageProgram.builder()
                .id(UUID.randomUUID())
                .curriculum(existing)
                .language(Language.FRENCH)
                .build();
        french.getLevels().add(LanguageLevel.A1);
        LanguageProgram german = LanguageProgram.builder()
                .id(UUID.randomUUID())
                .curriculum(existing)
                .language(Language.GERMAN)
                .build();
        german.getLevels().add(LanguageLevel.A1);
        existing.getPrograms().addAll(List.of(french, german));

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(authUserService.get()).thenReturn(principal);
        when(curriculumRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));
        when(curriculumRepository.save(existing)).thenReturn(existing);

        CompanyCurriculumDTO dto = curriculum(
                program(Language.FRENCH, List.of(LanguageLevel.C1), List.of(Certification.DALF)),
                program(Language.ENGLISH, List.of(LanguageLevel.B2), List.of(Certification.IELTS))
        );

        CompanyCurriculumDTO result = service.update(companyId, dto);

        assertEquals(2, existing.getPrograms().size());
        assertTrue(existing.getPrograms().contains(french));
        assertFalse(existing.getPrograms().contains(german));
        assertEquals(List.of(LanguageLevel.C1), List.copyOf(french.getLevels()));
        assertEquals(List.of(Language.ENGLISH, Language.FRENCH),
                result.getLanguages().stream().map(LanguageProgramDTO::getLanguage).toList());
        assertEquals(List.of(TargetAudience.ADULTS), result.getTargetAudiences());
    }
}
