package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.QuestionAssignmentAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuestionAssignmentAnswerRepository extends JpaRepository<QuestionAssignmentAnswer, UUID> {

    @Query("""
    SELECT a
    FROM QuestionAssignmentAnswer a
    LEFT JOIN FETCH a.selectedAlternative
    WHERE a.attempt.id = :attemptId
    """)
    List<QuestionAssignmentAnswer> findAllByAttemptId(UUID attemptId);

    Optional<QuestionAssignmentAnswer> findByAttemptIdAndItemId(UUID attemptId, UUID itemId);

    // Respostas ainda sem correção por tentativa; só tem significado para tentativas já enviadas.
    @Query("""
    SELECT a.attempt.id AS attemptId, COUNT(a) AS total
    FROM QuestionAssignmentAnswer a
    WHERE a.attempt.assignment.id = :assignmentId
      AND a.isCorrect IS NULL
    GROUP BY a.attempt.id
    """)
    List<PendingCount> countPendingByAssignmentId(UUID assignmentId);

    @Modifying
    @Query("""
    DELETE FROM QuestionAssignmentAnswer a
    WHERE a.attempt.id IN (
        SELECT t.id FROM QuestionAssignmentAttempt t WHERE t.assignment.courseClass.id = :courseClassId
    )
    """)
    void deleteAllByCourseClassId(UUID courseClassId);

    interface PendingCount {
        UUID getAttemptId();
        Long getTotal();
    }
}
