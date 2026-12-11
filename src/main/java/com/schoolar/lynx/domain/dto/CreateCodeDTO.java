package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AccessCodeRole;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Getter
@Setter
public class CreateCodeDTO {
    @NotNull
    private AccessCodeRole role;

    private Instant expiresAt;
}
