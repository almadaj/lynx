package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.CourseClassStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface CourseClassStudentRepository extends JpaRepository<CourseClassStudent, UUID> {
    boolean existsByCourseClassIdAndStudentId(UUID courseClassId, UUID studentId);
    Optional<CourseClassStudent> findByCourseClassIdAndStudentId(UUID classId, UUID studentId);

    @Query("""
    SELECT COUNT(cs)
    FROM CourseClassStudent cs
    JOIN cs.courseClass c
    WHERE c.company.id = :companyId
      AND (c.endDate IS NULL OR c.endDate >= :now)
    """)
    long countEnrollmentsInActiveClasses(UUID companyId, LocalDateTime now);
}
