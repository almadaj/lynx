package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.AccessCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccessCodeRepository extends JpaRepository<AccessCode, UUID> {
    boolean existsByCode(String code);
    List<AccessCode> findAllByCompanyId(UUID companyId);
    Optional<AccessCode> findByCodeAndActiveTrue(String code);
}

