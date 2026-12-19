package com.schoolar.lynx.domain.dto;

import jakarta.validation.constraints.Email;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class UserUpdateRequestDTO {
    private String name;
    @Email(message = "Email inválido")
    private String email;
    private LocalDate birth;
    private String currentPassword;
}
