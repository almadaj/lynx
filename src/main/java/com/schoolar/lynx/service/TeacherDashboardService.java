package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.TeacherDashboardDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.repository.QuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Todas as métricas são agregadas no banco (COUNT/SUM/GROUP BY), sem carregar entidades.
@Service
@RequiredArgsConstructor
public class TeacherDashboardService {
    private final CourseClassRepository courseClassRepository;
    private final CourseClassStudentRepository courseClassStudentRepository;
    private final QuestionRepository questionRepository;
    private final LearningProfileRepository learningProfileRepository;

    @Transactional(readOnly = true)
    public TeacherDashboardDTO build(User teacher, UUID companyId) {
        LocalDateTime now = LocalDateTime.now();
        UUID teacherId = teacher.getId();

        CourseClassRepository.TeacherClassSummary classes =
                courseClassRepository.summarizeByCompanyIdAndTeacherId(companyId, teacherId, now);
        QuestionRepository.QuestionOwnershipCount questions =
                questionRepository.countOwnAndInstitutionQuestions(companyId, teacherId);

        return TeacherDashboardDTO.builder()
                .totalClasses(classes.getTotal())
                .activeClasses(classes.getActive())
                .totalStudents(courseClassStudentRepository.countActiveStudentsOfTeacher(companyId, teacherId, now))
                .ownQuestions(questions.getOwn())
                .institutionQuestions(questions.getInstitution())
                .totalQuestions(questions.getOwn() + questions.getInstitution())
                .studentsByCurrentLevel(toLevelMap(
                        learningProfileRepository.countTeacherStudentsByCurrentLevel(companyId, teacherId, now)
                ))
                .certificationInterests(toCertificationMap(
                        learningProfileRepository.countTeacherStudentCertificationInterests(companyId, teacherId, now)
                ))
                .build();
    }

    private Map<LanguageLevel, Long> toLevelMap(List<LearningProfileRepository.LevelCount> counts) {
        Map<LanguageLevel, Long> result = new EnumMap<>(LanguageLevel.class);
        for (LanguageLevel level : LanguageLevel.values()) {
            result.put(level, 0L);
        }
        counts.forEach(count -> result.put(count.getLevel(), count.getTotal()));
        return result;
    }

    private Map<Certification, Long> toCertificationMap(List<LearningProfileRepository.CertificationCount> counts) {
        Map<Certification, Long> result = new LinkedHashMap<>();
        counts.forEach(count -> result.put(count.getCertification(), count.getTotal()));
        return result;
    }
}
