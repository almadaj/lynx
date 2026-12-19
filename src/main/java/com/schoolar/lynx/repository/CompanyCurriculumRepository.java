package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.CompanyCurriculum;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CompanyCurriculumRepository extends JpaRepository<CompanyCurriculum, UUID> {
    Optional<CompanyCurriculum> findByCompanyId(UUID companyId);
}
