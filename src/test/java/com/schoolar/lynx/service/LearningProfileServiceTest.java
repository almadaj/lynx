package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.LearningProfileDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LanguageSkill;
import com.schoolar.lynx.domain.enums.LearningGoal;
import com.schoolar.lynx.domain.model.LearningProfile;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LearningProfileServiceTest {
    @Mock
    private LearningProfileRepository learningProfileRepository;

    @Mock
    private AuthenticatedUserService authUserService;

    @InjectMocks
    private LearningProfileService service;

    private User student;

    @BeforeEach
    void setup() {
        student = new User();
        student.setId(UUID.randomUUID());
    }

    private LearningProfileDTO profile(
            LanguageLevel currentLevel,
            LanguageLevel targetLevel,
            List<LearningGoal> goals,
            List<Certification> certifications
    ) {
        return new LearningProfileDTO(
                Language.ENGLISH,
                currentLevel,
                targetLevel,
                new ArrayList<>(goals),
                new ArrayList<>(List.of(LanguageSkill.SPEAKING, LanguageSkill.LISTENING)),
                new ArrayList<>(certifications),
                null,
                null
        );
    }

    private void assertBadRequest(LearningProfileDTO dto, String message) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.validate(dto));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains(message), ex.getReason());
    }

    @Test
    void shouldReturnEmptyProfileWhenUserHasNone() {
        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.empty());

        LearningProfileDTO result = service.findMine();

        assertNull(result.getLanguage());
        assertTrue(result.getGoals().isEmpty());
    }

    @Test
    void shouldCreateProfileForLoggedUser() {
        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.empty());
        when(learningProfileRepository.save(any(LearningProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        LearningProfileDTO result = service.updateMine(profile(
                LanguageLevel.A2,
                LanguageLevel.B2,
                List.of(LearningGoal.CERTIFICATION, LearningGoal.PROFESSIONAL),
                List.of(Certification.TOEFL, Certification.IELTS)
        ));

        ArgumentCaptor<LearningProfile> captor = ArgumentCaptor.forClass(LearningProfile.class);
        verify(learningProfileRepository).save(captor.capture());
        LearningProfile saved = captor.getValue();

        assertSame(student, saved.getUser());
        assertEquals(Language.ENGLISH, saved.getLanguage());
        assertEquals(LanguageLevel.A2, saved.getCurrentLevel());
        assertEquals(LanguageLevel.B2, saved.getTargetLevel());
        assertNull(saved.getAssessedLevel());
        assertEquals(Set.of(LearningGoal.CERTIFICATION, LearningGoal.PROFESSIONAL), saved.getGoals());
        assertEquals(Set.of(LanguageSkill.SPEAKING, LanguageSkill.LISTENING), saved.getPrioritySkills());
        assertEquals(Set.of(Certification.TOEFL, Certification.IELTS), saved.getCertificationInterests());

        assertEquals(List.of(Certification.TOEFL, Certification.IELTS), result.getCertificationInterests());
    }

    @Test
    void shouldUpdateExistingProfileAndKeepAssessedLevel() {
        LearningProfile existing = LearningProfile.builder()
                .id(UUID.randomUUID())
                .user(student)
                .language(Language.SPANISH)
                .currentLevel(LanguageLevel.A1)
                .targetLevel(LanguageLevel.B1)
                .assessedLevel(LanguageLevel.A2)
                .build();
        existing.getGoals().add(LearningGoal.TRAVEL);
        existing.getCertificationInterests().add(Certification.DELE);

        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.of(existing));
        when(learningProfileRepository.save(existing)).thenReturn(existing);

        service.updateMine(profile(
                LanguageLevel.B1,
                LanguageLevel.C1,
                List.of(LearningGoal.ACADEMIC),
                List.of()
        ));

        assertEquals(Language.ENGLISH, existing.getLanguage());
        assertEquals(LanguageLevel.B1, existing.getCurrentLevel());
        assertEquals(LanguageLevel.C1, existing.getTargetLevel());
        assertEquals(LanguageLevel.A2, existing.getAssessedLevel());
        assertEquals(Set.of(LearningGoal.ACADEMIC), existing.getGoals());
        assertTrue(existing.getCertificationInterests().isEmpty());
    }

    @Test
    void shouldSaveGoalTitleAndDateTrimmingTitle() {
        LocalDate examDate = LocalDate.now().plusMonths(3);
        LearningProfileDTO dto = profile(LanguageLevel.A2, LanguageLevel.B2, List.of(LearningGoal.TRAVEL), List.of());
        dto.setGoalTitle("  Viagem para Londres  ");
        dto.setGoalDate(examDate);

        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.empty());
        when(learningProfileRepository.save(any(LearningProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        LearningProfileDTO result = service.updateMine(dto);

        assertEquals("Viagem para Londres", result.getGoalTitle());
        assertEquals(examDate, result.getGoalDate());
    }

    @Test
    void shouldKeepPastGoalDateWhenItDidNotChange() {
        LocalDate pastDate = LocalDate.now().minusDays(10);
        LearningProfile existing = LearningProfile.builder()
                .user(student)
                .goalTitle("TOEFL")
                .goalDate(pastDate)
                .build();
        LearningProfileDTO dto = profile(LanguageLevel.B1, LanguageLevel.C1, List.of(LearningGoal.ACADEMIC), List.of());
        dto.setGoalTitle("TOEFL");
        dto.setGoalDate(pastDate);

        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.of(existing));
        when(learningProfileRepository.save(existing)).thenReturn(existing);

        assertDoesNotThrow(() -> service.updateMine(dto));
        assertEquals(LanguageLevel.C1, existing.getTargetLevel());
    }

    @Test
    void shouldClearGoalWhenTitleAndDateAreRemoved() {
        LearningProfile existing = LearningProfile.builder()
                .user(student)
                .goalTitle("Viagem")
                .goalDate(LocalDate.now().plusDays(5))
                .build();

        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.of(existing));
        when(learningProfileRepository.save(existing)).thenReturn(existing);

        service.updateMine(profile(LanguageLevel.A1, LanguageLevel.A2, List.of(LearningGoal.TRAVEL), List.of()));

        assertNull(existing.getGoalTitle());
        assertNull(existing.getGoalDate());
    }

    @Test
    void shouldRejectGoalTitleWithoutDate() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.validateGoal("Prova", null, null));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("juntos"));
    }

    @Test
    void shouldRejectGoalDateWithoutTitle() {
        assertThrows(ResponseStatusException.class,
                () -> service.validateGoal(null, LocalDate.now().plusDays(1), null));
    }

    @Test
    void shouldRejectNewGoalDateInThePast() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.validateGoal("Prova", LocalDate.now().minusDays(1), null));
        assertTrue(ex.getReason().contains("passado"));
    }

    @Test
    void shouldAcceptGoalDateToday() {
        assertDoesNotThrow(() -> service.validateGoal("Prova", LocalDate.now(), null));
    }

    @Test
    void shouldRejectBlankGoalTitleWithDate() {
        LearningProfileDTO dto = profile(LanguageLevel.A1, LanguageLevel.A2, List.of(LearningGoal.TRAVEL), List.of());
        dto.setGoalTitle("   ");
        dto.setGoalDate(LocalDate.now().plusDays(1));

        when(authUserService.get()).thenReturn(student);
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> service.updateMine(dto));
        verify(learningProfileRepository, never()).save(any());
    }

    @Test
    void shouldNotSaveWhenProfileIsInvalid() {
        when(authUserService.get()).thenReturn(student);

        assertThrows(ResponseStatusException.class, () -> service.updateMine(profile(
                LanguageLevel.C1,
                LanguageLevel.A2,
                List.of(LearningGoal.TRAVEL),
                List.of()
        )));

        verify(learningProfileRepository, never()).save(any());
    }

    @Test
    void shouldAcceptSameCurrentAndTargetLevel() {
        assertDoesNotThrow(() -> service.validate(profile(
                LanguageLevel.B2, LanguageLevel.B2, List.of(LearningGoal.CONVERSATION), List.of()
        )));
    }

    @Test
    void shouldRejectTargetLevelBelowCurrentLevel() {
        assertBadRequest(
                profile(LanguageLevel.B2, LanguageLevel.B1, List.of(LearningGoal.TRAVEL), List.of()),
                "não pode ser inferior"
        );
    }

    @Test
    void shouldRejectCertificationsWithoutCertificationGoal() {
        assertBadRequest(
                profile(LanguageLevel.A2, LanguageLevel.B2, List.of(LearningGoal.TRAVEL), List.of(Certification.TOEFL)),
                "objetivo de certificação"
        );
    }

    @Test
    void shouldRejectCertificationFromAnotherLanguage() {
        assertBadRequest(
                profile(LanguageLevel.A2, LanguageLevel.B2, List.of(LearningGoal.CERTIFICATION), List.of(Certification.DELF)),
                "não pertence ao idioma"
        );
    }

    @Test
    void shouldRejectCertificationThatDoesNotCoverTargetLevel() {
        assertBadRequest(
                profile(LanguageLevel.A1, LanguageLevel.A2, List.of(LearningGoal.CERTIFICATION), List.of(Certification.TOEFL)),
                "abrange os níveis"
        );
    }

    @Test
    void shouldTreatNullCertificationsAsEmpty() {
        LearningProfileDTO dto = profile(LanguageLevel.A1, LanguageLevel.B1, List.of(LearningGoal.TRAVEL), List.of());
        dto.setCertificationInterests(null);

        assertDoesNotThrow(() -> service.validate(dto));
    }
}
