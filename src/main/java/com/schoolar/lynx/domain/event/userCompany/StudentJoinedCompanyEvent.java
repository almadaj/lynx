package com.schoolar.lynx.domain.event.userCompany;
import java.util.UUID;

public record StudentJoinedCompanyEvent(
        UUID userId,
        UUID companyId
) {}
