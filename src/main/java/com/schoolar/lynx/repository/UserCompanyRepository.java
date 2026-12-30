package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.UserCompany;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserCompanyRepository extends JpaRepository<UserCompany, UUID> {
    @EntityGraph(attributePaths = "company")
    List<UserCompany> findAllByUserId(UUID userId);
    Optional<UserCompany> findByUserIdAndCompanyId(UUID userId, UUID companyId);
    Optional<UserCompany> findByUserIdAndCompanyIdAndActiveTrue(UUID userId, UUID companyId);
    @EntityGraph(attributePaths = {"user", "company"})
    List<UserCompany> findAllByCompanyIdAndActiveTrueAndRoleIn(UUID companyId, Collection<Role> roles);
    Optional<UserCompany> findByIdAndCompanyId(UUID userCompanyId, UUID companyId);
    List<UserCompany> findAllByUserIdAndActiveTrue(UUID userId);
    Optional<UserCompany> findByUserIdAndActiveTrue(UUID userId);
    boolean existsByUserId(UUID userId);

    @Query("""
    SELECT uc.user.id
    FROM UserCompany uc
    WHERE uc.company.id = :companyId
      AND uc.role = :role
      AND uc.active = true
      AND uc.user.id IN :userIds
    """)
    List<UUID> findActiveMemberIdsByRole(UUID companyId, Role role, Collection<UUID> userIds);

    @Query("""
    SELECT uc.role AS role, COUNT(uc) AS total
    FROM UserCompany uc
    WHERE uc.company.id = :companyId
      AND uc.active = true
    GROUP BY uc.role
    """)
    List<RoleCount> countActiveMembersByRole(UUID companyId);

    // Aluno que só esteve em turmas já encerradas também é considerado sem turma.
    @Query("""
    SELECT COUNT(uc)
    FROM UserCompany uc
    WHERE uc.company.id = :companyId
      AND uc.active = true
      AND uc.role = com.schoolar.lynx.domain.enums.Role.STUDENT
      AND NOT EXISTS (
          SELECT 1
          FROM CourseClassStudent cs
          JOIN cs.courseClass c
          WHERE cs.student = uc.user
            AND c.company.id = :companyId
            AND (c.endDate IS NULL OR c.endDate >= :now)
      )
    """)
    long countActiveStudentsWithoutActiveClass(UUID companyId, LocalDateTime now);

    interface RoleCount {
        Role getRole();
        Long getTotal();
    }
}
