package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.StudentDashboardDTO;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.LearningProfile;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.LearningProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentDashboardServiceTest {
    @Mock
    private LearningProfileRepository learningProfileRepository;

    @InjectMocks
    private StudentDashboardService service;

    private User student;

    @BeforeEach
    void setup() {
        student = new User();
        student.setId(UUID.randomUUID());
    }

    @Test
    void shouldReturnLevelAndGoalFromLearningProfile() {
        LocalDate goalDate = LocalDate.now().plusMonths(3);
        LearningProfile profile = LearningProfile.builder()
                .user(student)
                .language(Language.ENGLISH)
                .currentLevel(LanguageLevel.B1)
                .targetLevel(LanguageLevel.C1)
                .assessedLevel(LanguageLevel.A2)
                .goalTitle("Passar no IELTS")
                .goalDate(goalDate)
                .build();
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.of(profile));

        StudentDashboardDTO result = service.build(student);

        assertEquals(Role.STUDENT, result.getRole());
        assertEquals(LanguageLevel.B1, result.getCurrentLevel());
        assertEquals("Passar no IELTS", result.getGoalTitle());
        assertEquals(goalDate, result.getGoalDate());
    }

    @Test
    void shouldReturnEmptyDashboardWhenStudentHasNoLearningProfile() {
        when(learningProfileRepository.findByUserId(student.getId())).thenReturn(Optional.empty());

        StudentDashboardDTO result = service.build(student);

        assertEquals(Role.STUDENT, result.getRole());
        assertNull(result.getCurrentLevel());
        assertNull(result.getGoalTitle());
        assertNull(result.getGoalDate());
    }
}
