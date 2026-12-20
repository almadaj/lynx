package com.schoolar.lynx.domain.event.userCompany;
import java.util.UUID;

public record UserJoinedCompanyEvent(
        UUID userId,
        UUID companyId
) {}
