package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.UserCompany;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserCompanyRepository extends JpaRepository<UserCompany, UUID> {
    List<UserCompany> findAllByUserId(UUID userId);
    Optional<UserCompany> findByUserIdAndCompanyId(UUID userId, UUID companyId);
    List<UserCompany> findAllByCompanyIdAndActiveTrueAndRoleIn(UUID companyId, Collection<Role> roles);
    Optional<UserCompany> findByIdAndCompanyId(UUID userCompanyId, UUID companyId);
    List<UserCompany> findAllByUserIdAndActiveTrue(UUID userId);
    Optional<UserCompany> findByUserIdAndActiveTrue(UUID userId);
    boolean existsByUserId(UUID userId);
}
