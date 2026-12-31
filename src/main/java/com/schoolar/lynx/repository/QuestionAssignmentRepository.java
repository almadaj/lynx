package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.QuestionAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuestionAssignmentRepository extends JpaRepository<QuestionAssignment, UUID> {

    @Query("""
    SELECT a
    FROM QuestionAssignment a
    JOIN FETCH a.courseClass
    JOIN FETCH a.author
    WHERE a.id = :id
      AND a.deletedAt IS NULL
    """)
    Optional<QuestionAssignment> findActiveById(UUID id);

    @Query("""
    SELECT a
    FROM QuestionAssignment a
    WHERE a.courseClass.id = :courseClassId
      AND a.deletedAt IS NULL
    ORDER BY a.availableFrom DESC
    """)
    List<QuestionAssignment> findActiveByCourseClassId(UUID courseClassId);

    // Aluno não enxerga listas agendadas para o futuro.
    @Query("""
    SELECT a
    FROM QuestionAssignment a
    WHERE a.courseClass.id = :courseClassId
      AND a.deletedAt IS NULL
      AND a.availableFrom <= :now
    ORDER BY a.availableFrom DESC
    """)
    List<QuestionAssignment> findStartedByCourseClassId(UUID courseClassId, LocalDateTime now);

    // Remove de fato, inclusive as já excluídas logicamente: a FK com a turma não tem cascade.
    // Itens e alternativas saem pelo ON DELETE CASCADE do banco.
    @Modifying
    @Query("DELETE FROM QuestionAssignment a WHERE a.courseClass.id = :courseClassId")
    void deleteAllByCourseClassId(UUID courseClassId);
}
