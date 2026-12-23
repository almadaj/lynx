package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.UserCompanyRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyAuthorizationService {

    private final UserCompanyRepository userCompanyRepository;
    private final AuthenticatedUserService authenticatedUserService;

    public Role getRole(UUID companyId) {
        User user = authenticatedUserService.get();

        return getUserRole(user.getId(), companyId);
    }

    /**
     * Considera apenas vínculos ativos: membro desativado na empresa não tem papel nela.
     */
    public Role getUserRole(UUID userId, UUID companyId) {
        return userCompanyRepository
                .findByUserIdAndCompanyIdAndActiveTrue(userId, companyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Usuário não pertence à empresa."
                ))
                .getRole();
    }

    public void require(Role minimumRole, UUID companyId) {
        Role current = getRole(companyId);

        if (!current.hasPermission(minimumRole)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente");
        }
    }

    /**
     * Exige que o usuário autenticado tenha o papel mínimo em pelo menos uma empresa ativa.
     * Usado em operações que não pertencem a uma empresa específica.
     */
    public void requireInAnyCompany(Role minimumRole) {
        User user = authenticatedUserService.get();

        boolean allowed = userCompanyRepository
                .findAllByUserIdAndActiveTrue(user.getId())
                .stream()
                .anyMatch(uc -> uc.getRole().hasPermission(minimumRole));

        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permissão insuficiente");
        }
    }
}