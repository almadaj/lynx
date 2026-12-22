package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.ManagementDashboardDTO;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LearningGoal;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManagementDashboardServiceTest {
    @Mock
    private CourseClassRepository courseClassRepository;

    @Mock
    private CourseClassStudentRepository courseClassStudentRepository;

    @Mock
    private UserCompanyRepository userCompanyRepository;

    @Mock
    private LearningProfileRepository learningProfileRepository;

    @InjectMocks
    private ManagementDashboardService service;

    private UUID companyId;

    @BeforeEach
    void setup() {
        companyId = UUID.randomUUID();
    }

    @Test
    void shouldAggregateCompanyMetrics() {
        when(courseClassRepository.summarizeByCompanyId(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(new ClassSummary(5L, 4L, 1L, 80L));
        when(courseClassStudentRepository.countEnrollmentsInActiveClasses(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(60L);
        when(userCompanyRepository.countActiveMembersByRole(companyId)).thenReturn(List.of(
                new RoleCount(Role.STUDENT, 70L),
                new RoleCount(Role.TEACHER, 3L),
                new RoleCount(Role.HEADTEACHER, 1L),
                new RoleCount(Role.PRINCIPAL, 1L)
        ));
        when(userCompanyRepository.countActiveStudentsWithoutActiveClass(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(12L);
        when(courseClassRepository.countActiveByLevel(eq(companyId), any(LocalDateTime.class))).thenReturn(List.of(
                new ClassLevelCount(LanguageLevel.A1, 3L),
                new ClassLevelCount(LanguageLevel.B2, 1L)
        ));
        when(learningProfileRepository.countStudentsByCurrentLevel(companyId)).thenReturn(List.of(
                new ProfileLevelCount(LanguageLevel.A2, 20L),
                new ProfileLevelCount(LanguageLevel.B1, 15L)
        ));
        when(learningProfileRepository.countStudentLearningGoals(companyId)).thenReturn(List.of(
                new GoalCount(LearningGoal.PROFESSIONAL, 18L),
                new GoalCount(LearningGoal.TRAVEL, 9L)
        ));

        ManagementDashboardDTO result = service.build(companyId, Role.PRINCIPAL);

        assertEquals(Role.PRINCIPAL, result.getRole());
        assertEquals(5L, result.getTotalClasses());
        assertEquals(4L, result.getActiveClasses());
        assertEquals(1L, result.getActiveClassesWithoutTeacher());
        assertEquals(70L, result.getTotalStudents());
        assertEquals(4L, result.getActiveTeachers());
        assertEquals(12L, result.getStudentsWithoutClass());
        assertEquals(75.0, result.getOccupancyRate());

        assertEquals(List.of(LanguageLevel.values()), List.copyOf(result.getActiveClassesByLevel().keySet()));
        assertEquals(3L, result.getActiveClassesByLevel().get(LanguageLevel.A1));
        assertEquals(1L, result.getActiveClassesByLevel().get(LanguageLevel.B2));
        assertEquals(0L, result.getActiveClassesByLevel().get(LanguageLevel.C2));

        assertEquals(20L, result.getStudentsByCurrentLevel().get(LanguageLevel.A2));
        assertEquals(0L, result.getStudentsByCurrentLevel().get(LanguageLevel.A1));
        assertEquals(35L, result.getStudentsWithLearningProfile());

        assertEquals(List.of(LearningGoal.values()), List.copyOf(result.getLearningGoals().keySet()));
        assertEquals(18L, result.getLearningGoals().get(LearningGoal.PROFESSIONAL));
        assertEquals(9L, result.getLearningGoals().get(LearningGoal.TRAVEL));
        assertEquals(0L, result.getLearningGoals().get(LearningGoal.IMMIGRATION));
    }

    @Test
    void shouldReturnZeroedDashboardForEmptyCompany() {
        when(courseClassRepository.summarizeByCompanyId(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(new ClassSummary(0L, 0L, 0L, 0L));
        when(courseClassStudentRepository.countEnrollmentsInActiveClasses(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(0L);
        when(userCompanyRepository.countActiveMembersByRole(companyId)).thenReturn(List.of());
        when(userCompanyRepository.countActiveStudentsWithoutActiveClass(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(0L);
        when(courseClassRepository.countActiveByLevel(eq(companyId), any(LocalDateTime.class))).thenReturn(List.of());
        when(learningProfileRepository.countStudentsByCurrentLevel(companyId)).thenReturn(List.of());
        when(learningProfileRepository.countStudentLearningGoals(companyId)).thenReturn(List.of());

        ManagementDashboardDTO result = service.build(companyId, Role.ADMIN);

        assertEquals(Role.ADMIN, result.getRole());
        assertEquals(0L, result.getTotalStudents());
        assertEquals(0L, result.getActiveTeachers());
        assertNull(result.getOccupancyRate());
        assertEquals(LanguageLevel.values().length, result.getActiveClassesByLevel().size());
        assertTrue(result.getActiveClassesByLevel().values().stream().allMatch(total -> total == 0L));
        assertEquals(0L, result.getStudentsWithLearningProfile());
        assertEquals(LearningGoal.values().length, result.getLearningGoals().size());
        assertTrue(result.getLearningGoals().values().stream().allMatch(total -> total == 0L));
    }

    @Test
    void shouldRoundOccupancyRateToOneDecimal() {
        when(courseClassRepository.summarizeByCompanyId(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(new ClassSummary(1L, 1L, 0L, 3L));
        when(courseClassStudentRepository.countEnrollmentsInActiveClasses(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(2L);
        when(userCompanyRepository.countActiveMembersByRole(companyId)).thenReturn(List.of());
        when(courseClassRepository.countActiveByLevel(eq(companyId), any(LocalDateTime.class))).thenReturn(List.of());
        when(learningProfileRepository.countStudentsByCurrentLevel(companyId)).thenReturn(List.of());
        when(learningProfileRepository.countStudentLearningGoals(companyId)).thenReturn(List.of());

        ManagementDashboardDTO result = service.build(companyId, Role.PRINCIPAL);

        assertEquals(66.7, result.getOccupancyRate());
    }

    private record ClassSummary(Long total, Long active, Long activeWithoutTeacher, Long activeCapacity)
            implements CourseClassRepository.ClassSummary {
        public Long getTotal() { return total; }
        public Long getActive() { return active; }
        public Long getActiveWithoutTeacher() { return activeWithoutTeacher; }
        public Long getActiveCapacity() { return activeCapacity; }
    }

    private record ClassLevelCount(LanguageLevel level, Long total) implements CourseClassRepository.LevelCount {
        public LanguageLevel getLevel() { return level; }
        public Long getTotal() { return total; }
    }

    private record ProfileLevelCount(LanguageLevel level, Long total) implements LearningProfileRepository.LevelCount {
        public LanguageLevel getLevel() { return level; }
        public Long getTotal() { return total; }
    }

    private record RoleCount(Role role, Long total) implements UserCompanyRepository.RoleCount {
        public Role getRole() { return role; }
        public Long getTotal() { return total; }
    }

    private record GoalCount(LearningGoal goal, Long total) implements LearningProfileRepository.GoalCount {
        public LearningGoal getGoal() { return goal; }
        public Long getTotal() { return total; }
    }
}
