package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.Question;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface QuestionRepository extends JpaRepository<Question, UUID>, JpaSpecificationExecutor<Question> {
    @Query("""
    SELECT q
    FROM Question q
    WHERE q.deletedAt IS NULL
        AND (
            LOWER(q.header) LIKE LOWER(CONCAT('%', :search, '%'))
            OR
            LOWER(q.body) LIKE LOWER(CONCAT('%', :search, '%'))
            OR
            LOWER(q.footer) LIKE LOWER(CONCAT('%', :search, '%'))
        )
    """)
    Page<Question> findAllActive(@Param("search")String search, Pageable pageable);

    // Questões do autor e institucionais (privacy = 1) de outros autores, sem sobreposição entre as contagens.
    @Query("""
    SELECT COALESCE(SUM(CASE WHEN q.author.id = :authorId THEN 1 ELSE 0 END), 0) AS own,
           COALESCE(SUM(CASE WHEN q.author.id <> :authorId THEN 1 ELSE 0 END), 0) AS institution
    FROM Question q
    WHERE q.company.id = :companyId
      AND q.deletedAt IS NULL
      AND (q.author.id = :authorId OR q.privacy = 1)
    """)
    QuestionOwnershipCount countOwnAndInstitutionQuestions(UUID companyId, UUID authorId);

    interface QuestionOwnershipCount {
        Long getOwn();
        Long getInstitution();
    }
}
