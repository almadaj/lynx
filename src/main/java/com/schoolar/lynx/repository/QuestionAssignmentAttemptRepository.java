package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.QuestionAssignmentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuestionAssignmentAttemptRepository extends JpaRepository<QuestionAssignmentAttempt, UUID> {

    @Query("""
    SELECT t
    FROM QuestionAssignmentAttempt t
    JOIN FETCH t.assignment a
    JOIN FETCH a.courseClass
    JOIN FETCH t.student
    WHERE t.id = :id
      AND a.deletedAt IS NULL
    """)
    Optional<QuestionAssignmentAttempt> findWithAssignmentById(UUID id);

    @Query("""
    SELECT t
    FROM QuestionAssignmentAttempt t
    JOIN FETCH t.assignment a
    JOIN FETCH a.courseClass
    JOIN FETCH t.student
    WHERE a.id = :assignmentId
      AND t.student.id = :studentId
    """)
    Optional<QuestionAssignmentAttempt> findByAssignmentIdAndStudentId(UUID assignmentId, UUID studentId);

    @Query("""
    SELECT t
    FROM QuestionAssignmentAttempt t
    JOIN FETCH t.student
    WHERE t.assignment.id = :assignmentId
    """)
    List<QuestionAssignmentAttempt> findAllByAssignmentId(UUID assignmentId);

    List<QuestionAssignmentAttempt> findAllByStudentIdAndAssignmentIdIn(UUID studentId, Collection<UUID> assignmentIds);

    boolean existsByAssignmentId(UUID assignmentId);

    @Modifying
    @Query("""
    DELETE FROM QuestionAssignmentAttempt t
    WHERE t.assignment.id IN (
        SELECT a.id FROM QuestionAssignment a WHERE a.courseClass.id = :courseClassId
    )
    """)
    void deleteAllByCourseClassId(UUID courseClassId);
}
