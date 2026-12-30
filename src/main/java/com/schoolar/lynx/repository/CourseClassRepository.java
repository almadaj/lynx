package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.CourseClass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseClassRepository extends JpaRepository<CourseClass, UUID> {
    @Query("""
    SELECT c
    FROM CourseClass c
    LEFT JOIN FETCH c.teacher
    LEFT JOIN FETCH c.students s
    LEFT JOIN FETCH s.student
    WHERE c.id = :id
    """)
    Optional<CourseClass> findByIdWithStudents(UUID id);

    // Aluno só enxerga turmas ativas da instituição em que é aluno.
    @Query("""
    SELECT DISTINCT c
    FROM CourseClassStudent cs
    JOIN cs.courseClass c
    LEFT JOIN FETCH c.teacher
    WHERE cs.student.id = :studentId
      AND c.company.id = :companyId
      AND (c.endDate IS NULL OR c.endDate >= :now)
    """)
    List<CourseClass> findActiveClassesByStudentIdAndCompanyId(UUID studentId, UUID companyId, LocalDateTime now);

    @Query("""
    SELECT DISTINCT c
    FROM CourseClass c
    LEFT JOIN FETCH c.teacher
    LEFT JOIN FETCH c.students s
    LEFT JOIN FETCH s.student
    WHERE c.teacher.id = :teacherId
    """)
    List<CourseClass> findByTeacherIdWithStudents(UUID teacherId);

    @Query("""
    SELECT c
    FROM CourseClass c
    LEFT JOIN FETCH c.teacher
    WHERE c.company.id = :companyId
    """)
    List<CourseClass> findByCompanyIdWithTeacher(UUID companyId);

    // active = true: sem término ou término ainda não alcançado; active = false: já encerradas.
    @Query("""
    SELECT c
    FROM CourseClass c
    LEFT JOIN FETCH c.teacher
    WHERE c.company.id = :companyId
      AND ((:active = true AND (c.endDate IS NULL OR c.endDate >= :now))
        OR (:active = false AND c.endDate < :now))
    """)
    List<CourseClass> findByCompanyIdAndActive(UUID companyId, boolean active, LocalDateTime now);

    @Query("""
    SELECT c
    FROM CourseClass c
    LEFT JOIN FETCH c.teacher
    WHERE c.teacher.id = :teacherId
      AND c.company.id = :companyId
      AND ((:active = true AND (c.endDate IS NULL OR c.endDate >= :now))
        OR (:active = false AND c.endDate < :now))
    """)
    List<CourseClass> findByTeacherIdAndCompanyIdAndActive(
            UUID teacherId,
            UUID companyId,
            boolean active,
            LocalDateTime now
    );

    // Turma ativa: sem data de término ou com término ainda não alcançado.
    @Query("""
    SELECT COUNT(c) AS total,
           COALESCE(SUM(CASE WHEN c.endDate IS NULL OR c.endDate >= :now THEN 1 ELSE 0 END), 0) AS active,
           COALESCE(SUM(CASE WHEN (c.endDate IS NULL OR c.endDate >= :now) AND c.teacher IS NULL
                             THEN 1 ELSE 0 END), 0) AS activeWithoutTeacher,
           COALESCE(SUM(CASE WHEN c.endDate IS NULL OR c.endDate >= :now
                             THEN c.maxStudents ELSE 0 END), 0) AS activeCapacity
    FROM CourseClass c
    WHERE c.company.id = :companyId
    """)
    ClassSummary summarizeByCompanyId(UUID companyId, LocalDateTime now);

    @Query("""
    SELECT c.level AS level, COUNT(c) AS total
    FROM CourseClass c
    WHERE c.company.id = :companyId
      AND (c.endDate IS NULL OR c.endDate >= :now)
    GROUP BY c.level
    """)
    List<LevelCount> countActiveByLevel(UUID companyId, LocalDateTime now);

    @Query("""
    SELECT COUNT(c) AS total,
           COALESCE(SUM(CASE WHEN c.endDate IS NULL OR c.endDate >= :now THEN 1 ELSE 0 END), 0) AS active
    FROM CourseClass c
    WHERE c.company.id = :companyId
      AND c.teacher.id = :teacherId
    """)
    TeacherClassSummary summarizeByCompanyIdAndTeacherId(UUID companyId, UUID teacherId, LocalDateTime now);

    interface TeacherClassSummary {
        Long getTotal();
        Long getActive();
    }

    interface ClassSummary {
        Long getTotal();
        Long getActive();
        Long getActiveWithoutTeacher();
        Long getActiveCapacity();
    }

    interface LevelCount {
        LanguageLevel getLevel();
        Long getTotal();
    }
}
