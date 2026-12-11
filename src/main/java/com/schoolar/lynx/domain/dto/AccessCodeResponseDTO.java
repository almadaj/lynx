package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.AccessCodeRole;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@RequiredArgsConstructor
public class AccessCodeResponseDTO {
    private UUID id;
    private String code;
    private AccessCodeRole role;
    private boolean active;
    private Instant createdAt;
    private Instant expiresAt;
}
