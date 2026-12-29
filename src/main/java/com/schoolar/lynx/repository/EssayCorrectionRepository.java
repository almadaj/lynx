package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.model.EssayCorrection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EssayCorrectionRepository extends JpaRepository<EssayCorrection, UUID>, JpaSpecificationExecutor<EssayCorrection> {

    // Uso da cota: pedidos à IA no período, menos os que falharam.
    long countByStudentIdAndAiStatusNotAndAiRequestedAtGreaterThanEqual(
            UUID studentId,
            EssayAiStatus aiStatus,
            LocalDateTime from
    );

    @Query("""
    SELECT COALESCE(MAX(c.attemptNumber), 0)
    FROM EssayCorrection c
    WHERE c.student.id = :studentId
      AND c.baseText.id = :baseTextId
    """)
    int findLastAttemptNumber(UUID studentId, UUID baseTextId);

    @EntityGraph(attributePaths = {"student", "baseText", "reviewer"})
    Optional<EssayCorrection> findDetailedById(UUID id);

    // Correção em segundo plano: o texto de base vai para a IA, o aluno e a instituição para a notificação.
    @EntityGraph(attributePaths = {"student", "baseText", "company"})
    Optional<EssayCorrection> findForProcessingById(UUID id);

    // A fila mostra aluno e texto de base: carrega junto para evitar N+1.
    @Override
    @EntityGraph(attributePaths = {"student", "baseText"})
    Page<EssayCorrection> findAll(Specification<EssayCorrection> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"student", "baseText", "reviewer"})
    List<EssayCorrection> findAllByStudentIdAndBaseTextIdOrderByAttemptNumberAsc(UUID studentId, UUID baseTextId);
}
