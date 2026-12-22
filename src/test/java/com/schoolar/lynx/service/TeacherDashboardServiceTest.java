package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.TeacherDashboardDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.repository.QuestionRepository;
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
class TeacherDashboardServiceTest {
    @Mock
    private CourseClassRepository courseClassRepository;

    @Mock
    private CourseClassStudentRepository courseClassStudentRepository;

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private LearningProfileRepository learningProfileRepository;

    @InjectMocks
    private TeacherDashboardService service;

    private User teacher;
    private UUID companyId;

    @BeforeEach
    void setup() {
        teacher = new User();
        teacher.setId(UUID.randomUUID());
        companyId = UUID.randomUUID();
    }

    @Test
    void shouldAggregateTeacherMetricsWithinCompany() {
        when(courseClassRepository.summarizeByCompanyIdAndTeacherId(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(new TeacherClassSummary(4L, 3L));
        when(courseClassStudentRepository.countActiveStudentsOfTeacher(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(42L);
        when(questionRepository.countOwnAndInstitutionQuestions(companyId, teacher.getId()))
                .thenReturn(new QuestionOwnershipCount(12L, 40L));
        when(learningProfileRepository.countTeacherStudentsByCurrentLevel(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new LevelCount(LanguageLevel.A2, 10L),
                        new LevelCount(LanguageLevel.B1, 8L)
                ));
        when(learningProfileRepository.countTeacherStudentCertificationInterests(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new CertificationCount(Certification.IELTS, 7L),
                        new CertificationCount(Certification.TOEFL, 3L)
                ));

        TeacherDashboardDTO result = service.build(teacher, companyId);

        assertEquals(Role.TEACHER, result.getRole());
        assertEquals(4L, result.getTotalClasses());
        assertEquals(3L, result.getActiveClasses());
        assertEquals(42L, result.getTotalStudents());
        assertEquals(12L, result.getOwnQuestions());
        assertEquals(40L, result.getInstitutionQuestions());
        assertEquals(52L, result.getTotalQuestions());

        assertEquals(List.of(LanguageLevel.values()), List.copyOf(result.getStudentsByCurrentLevel().keySet()));
        assertEquals(10L, result.getStudentsByCurrentLevel().get(LanguageLevel.A2));
        assertEquals(8L, result.getStudentsByCurrentLevel().get(LanguageLevel.B1));
        assertEquals(0L, result.getStudentsByCurrentLevel().get(LanguageLevel.C2));

        assertEquals(List.of(Certification.IELTS, Certification.TOEFL),
                List.copyOf(result.getCertificationInterests().keySet()));
        assertEquals(7L, result.getCertificationInterests().get(Certification.IELTS));
    }

    @Test
    void shouldReturnZeroedDashboardForTeacherWithoutClassesOrQuestions() {
        when(courseClassRepository.summarizeByCompanyIdAndTeacherId(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(new TeacherClassSummary(0L, 0L));
        when(courseClassStudentRepository.countActiveStudentsOfTeacher(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(0L);
        when(questionRepository.countOwnAndInstitutionQuestions(companyId, teacher.getId()))
                .thenReturn(new QuestionOwnershipCount(0L, 0L));
        when(learningProfileRepository.countTeacherStudentsByCurrentLevel(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(List.of());
        when(learningProfileRepository.countTeacherStudentCertificationInterests(eq(companyId), eq(teacher.getId()), any(LocalDateTime.class)))
                .thenReturn(List.of());

        TeacherDashboardDTO result = service.build(teacher, companyId);

        assertEquals(0L, result.getTotalClasses());
        assertEquals(0L, result.getTotalStudents());
        assertEquals(0L, result.getTotalQuestions());
        assertEquals(LanguageLevel.values().length, result.getStudentsByCurrentLevel().size());
        assertTrue(result.getStudentsByCurrentLevel().values().stream().allMatch(total -> total == 0L));
        assertTrue(result.getCertificationInterests().isEmpty());
    }

    private record TeacherClassSummary(Long total, Long active) implements CourseClassRepository.TeacherClassSummary {
        public Long getTotal() { return total; }
        public Long getActive() { return active; }
    }

    private record QuestionOwnershipCount(Long own, Long institution)
            implements QuestionRepository.QuestionOwnershipCount {
        public Long getOwn() { return own; }
        public Long getInstitution() { return institution; }
    }

    private record CertificationCount(Certification certification, Long total)
            implements LearningProfileRepository.CertificationCount {
        public Certification getCertification() { return certification; }
        public Long getTotal() { return total; }
    }

    private record LevelCount(LanguageLevel level, Long total) implements LearningProfileRepository.LevelCount {
        public LanguageLevel getLevel() { return level; }
        public Long getTotal() { return total; }
    }
}
