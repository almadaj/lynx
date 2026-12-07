package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.AccessCodeResponseDTO;
import com.schoolar.lynx.domain.model.AccessCode;
public class AccessCodeMapper {
    public static AccessCodeResponseDTO toResponse(AccessCode accessCode) {
        AccessCodeResponseDTO dto = new AccessCodeResponseDTO();

        dto.setId(accessCode.getId());
        dto.setCode(accessCode.getCode());
        dto.setRole(accessCode.getRole());
        dto.setActive(accessCode.isActive());
        dto.setCreatedAt(accessCode.getCreatedAt());
        dto.setExpiresAt(accessCode.getExpiresAt());

        return dto;
    }
}