package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LanguageLevel;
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
    SELECT cert AS certification, COUNT(lp) AS total
    FROM UserCompany uc
    JOIN LearningProfile lp ON lp.user = uc.user
    JOIN lp.certificationInterests cert
    WHERE uc.company.id = :companyId
      AND uc.active = true
      AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
    GROUP BY cert
    ORDER BY COUNT(lp) DESC
    """)
    List<CertificationCount> countStudentCertificationInterests(UUID companyId);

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
    SELECT cert AS certification, COUNT(lp) AS total
    FROM LearningProfile lp
    JOIN lp.certificationInterests cert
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
    GROUP BY cert
    ORDER BY COUNT(lp) DESC
    """)
    List<CertificationCount> countTeacherStudentCertificationInterests(UUID companyId, UUID teacherId, LocalDateTime now);

    interface LevelCount {
        LanguageLevel getLevel();
        Long getTotal();
    }

    interface CertificationCount {
        Certification getCertification();
        Long getTotal();
    }
}
