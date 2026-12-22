package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LanguageSkill;
import com.schoolar.lynx.domain.enums.LearningGoal;
import com.schoolar.lynx.domain.model.LearningProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearningProfileRepository extends JpaRepository<LearningProfile, UUID> {
    Optional<LearningProfile> findByUserId(UUID userId);

    @Query("""
    SELECT lp.currentLevel AS level, COUNT(lp) AS total
    FROM UserCompany uc
    JOIN LearningProfile lp ON lp.user = uc.user
    WHERE uc.company.id = :companyId
      AND uc.active = true
      AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
    GROUP BY lp.currentLevel
    """)
    List<LevelCount> countStudentsByCurrentLevel(UUID companyId);

    @Query("""
    SELECT goal AS goal, COUNT(lp) AS total
    FROM UserCompany uc
    JOIN LearningProfile lp ON lp.user = uc.user
    JOIN lp.goals goal
    WHERE uc.company.id = :companyId
      AND uc.active = true
      AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
    GROUP BY goal
    """)
    List<GoalCount> countStudentLearningGoals(UUID companyId);

    @Query("""
    SELECT lp.currentLevel AS level, COUNT(lp) AS total
    FROM LearningProfile lp
    WHERE lp.user.id IN (
        SELECT cs.student.id
        FROM CourseClassStudent cs
        JOIN cs.courseClass c
        WHERE c.company.id = :companyId
          AND c.teacher.id = :teacherId
          AND (c.endDate IS NULL OR c.endDate >= :now)
    )
      AND EXISTS (
          SELECT 1
          FROM UserCompany uc
          WHERE uc.user = lp.user
            AND uc.company.id = :companyId
            AND uc.active = true
            AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
      )
    GROUP BY lp.currentLevel
    """)
    List<LevelCount> countTeacherStudentsByCurrentLevel(UUID companyId, UUID teacherId, LocalDateTime now);

    @Query("""
    SELECT goal AS goal, COUNT(lp) AS total
    FROM LearningProfile lp
    JOIN lp.goals goal
    WHERE lp.user.id IN (
        SELECT cs.student.id
        FROM CourseClassStudent cs
        JOIN cs.courseClass c
        WHERE c.company.id = :companyId
          AND c.teacher.id = :teacherId
          AND (c.endDate IS NULL OR c.endDate >= :now)
    )
      AND EXISTS (
          SELECT 1
          FROM UserCompany uc
          WHERE uc.user = lp.user
            AND uc.company.id = :companyId
            AND uc.active = true
            AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
      )
    GROUP BY goal
    """)
    List<GoalCount> countTeacherStudentLearningGoals(UUID companyId, UUID teacherId, LocalDateTime now);

    @Query("""
    SELECT skill AS skill, COUNT(lp) AS total
    FROM LearningProfile lp
    JOIN lp.prioritySkills skill
    WHERE lp.user.id IN (
        SELECT cs.student.id
        FROM CourseClassStudent cs
        JOIN cs.courseClass c
        WHERE c.company.id = :companyId
          AND c.teacher.id = :teacherId
          AND (c.endDate IS NULL OR c.endDate >= :now)
    )
      AND EXISTS (
          SELECT 1
          FROM UserCompany uc
          WHERE uc.user = lp.user
            AND uc.company.id = :companyId
            AND uc.active = true
            AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
      )
    GROUP BY skill
    """)
    List<SkillCount> countTeacherStudentPrioritySkills(UUID companyId, UUID teacherId, LocalDateTime now);

    interface LevelCount {
        LanguageLevel getLevel();
        Long getTotal();
    }

    interface SkillCount {
        LanguageSkill getSkill();
        Long getTotal();
    }

    interface GoalCount {
        LearningGoal getGoal();
        Long getTotal();
    }
}
