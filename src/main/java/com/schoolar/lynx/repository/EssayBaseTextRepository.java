package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.EssayBaseText;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EssayBaseTextRepository extends JpaRepository<EssayBaseText, UUID>, JpaSpecificationExecutor<EssayBaseText> {

    // A lista mostra o nome do autor: carrega junto para evitar N+1.
    @Override
    @EntityGraph(attributePaths = "author")
    List<EssayBaseText> findAll(Specification<EssayBaseText> spec, Sort sort);

    @EntityGraph(attributePaths = "author")
    Optional<EssayBaseText> findWithAuthorByIdAndDeletedAtIsNull(UUID id);
}
