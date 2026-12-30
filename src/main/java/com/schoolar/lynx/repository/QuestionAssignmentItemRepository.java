package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.QuestionAssignmentItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface QuestionAssignmentItemRepository extends JpaRepository<QuestionAssignmentItem, UUID> {

    @Query("""
    SELECT DISTINCT i
    FROM QuestionAssignmentItem i
    LEFT JOIN FETCH i.alternatives
    WHERE i.assignment.id = :assignmentId
    ORDER BY i.itemOrder
    """)
    List<QuestionAssignmentItem> findAllWithAlternativesByAssignmentId(UUID assignmentId);

    long countByAssignmentId(UUID assignmentId);

    @Query("""
    SELECT i.assignment.id AS assignmentId, COUNT(i) AS total
    FROM QuestionAssignmentItem i
    WHERE i.assignment.id IN :assignmentIds
    GROUP BY i.assignment.id
    """)
    List<ItemCount> countByAssignmentIds(Collection<UUID> assignmentIds);

    interface ItemCount {
        UUID getAssignmentId();
        Long getTotal();
    }
}
