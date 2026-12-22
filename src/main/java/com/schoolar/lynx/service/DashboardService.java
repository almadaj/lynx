package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.DashboardDTO;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final AuthenticatedUserService authUserService;
    private final CompanyAuthorizationService authorizationService;
    private final StudentDashboardService studentDashboardService;
    private final ManagementDashboardService managementDashboardService;

    // A role é resolvida pelo vínculo do usuário autenticado com a empresa, nunca informada pelo cliente.
    @Transactional(readOnly = true)
    public DashboardDTO findMine(UUID companyId) {
        User loggedUser = authUserService.get();
        Role role = authorizationService.getUserRole(loggedUser.getId(), companyId);

        return switch (role) {
            case STUDENT -> studentDashboardService.build(loggedUser);
            case HEADTEACHER, PRINCIPAL, ADMIN -> managementDashboardService.build(companyId, role);
            case TEACHER -> throw new ResponseStatusException(
                    HttpStatus.NOT_IMPLEMENTED,
                    "Dashboard ainda não disponível para este perfil"
            );
        };
    }
}
