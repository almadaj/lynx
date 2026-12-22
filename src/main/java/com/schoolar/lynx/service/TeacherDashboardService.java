package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.TeacherDashboardDTO;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LanguageSkill;
import com.schoolar.lynx.domain.enums.LearningGoal;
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
                .learningGoals(toGoalMap(
                        learningProfileRepository.countTeacherStudentLearningGoals(companyId, teacherId, now)
                ))
                .prioritySkills(toSkillMap(
                        learningProfileRepository.countTeacherStudentPrioritySkills(companyId, teacherId, now)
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

    private Map<LearningGoal, Long> toGoalMap(List<LearningProfileRepository.GoalCount> counts) {
        Map<LearningGoal, Long> result = new EnumMap<>(LearningGoal.class);
        for (LearningGoal goal : LearningGoal.values()) {
            result.put(goal, 0L);
        }
        counts.forEach(count -> result.put(count.getGoal(), count.getTotal()));
        return result;
    }

    private Map<LanguageSkill, Long> toSkillMap(List<LearningProfileRepository.SkillCount> counts) {
        Map<LanguageSkill, Long> result = new EnumMap<>(LanguageSkill.class);
        for (LanguageSkill skill : LanguageSkill.values()) {
            result.put(skill, 0L);
        }
        counts.forEach(count -> result.put(count.getSkill(), count.getTotal()));
        return result;
    }
}
