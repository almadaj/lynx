package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Role;

// Cada role possui seu próprio contrato de dashboard; o campo role permite ao front identificar qual recebeu.
public sealed interface DashboardDTO permits StudentDashboardDTO, TeacherDashboardDTO, ManagementDashboardDTO {
    Role getRole();
}
