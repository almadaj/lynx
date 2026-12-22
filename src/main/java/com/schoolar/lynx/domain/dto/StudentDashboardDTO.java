package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
@AllArgsConstructor
public final class StudentDashboardDTO implements DashboardDTO {
    private final LanguageLevel currentLevel;
    private final String goalTitle;
    private final LocalDate goalDate;

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }
}
