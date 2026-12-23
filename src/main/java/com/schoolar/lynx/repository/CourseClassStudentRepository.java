package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.CourseClassStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseClassStudentRepository extends JpaRepository<CourseClassStudent, UUID> {
    boolean existsByCourseClassIdAndStudentId(UUID courseClassId, UUID studentId);

    @Query("""
    SELECT cs.courseClass.id AS courseClassId, COUNT(cs) AS total
    FROM CourseClassStudent cs
    WHERE cs.courseClass.id IN :courseClassIds
    GROUP BY cs.courseClass.id
    """)
    List<StudentCount> countStudentsByCourseClassIds(Collection<UUID> courseClassIds);
    Optional<CourseClassStudent> findByCourseClassIdAndStudentId(UUID classId, UUID studentId);

    @Query("""
    SELECT COUNT(cs)
    FROM CourseClassStudent cs
    JOIN cs.courseClass c
    WHERE c.company.id = :companyId
      AND (c.endDate IS NULL OR c.endDate >= :now)
    """)
    long countEnrollmentsInActiveClasses(UUID companyId, LocalDateTime now);

    // Aluno em mais de uma turma do professor conta uma vez; vínculos inativos com a instituição são ignorados.
    @Query("""
    SELECT COUNT(DISTINCT cs.student.id)
    FROM CourseClassStudent cs
    JOIN cs.courseClass c
    WHERE c.company.id = :companyId
      AND c.teacher.id = :teacherId
      AND (c.endDate IS NULL OR c.endDate >= :now)
      AND EXISTS (
          SELECT 1
          FROM UserCompany uc
          WHERE uc.user = cs.student
            AND uc.company.id = :companyId
            AND uc.active = true
            AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
      )
    """)
    long countActiveStudentsOfTeacher(UUID companyId, UUID teacherId, LocalDateTime now);

    interface StudentCount {
        UUID getCourseClassId();
        Long getTotal();
    }
}
