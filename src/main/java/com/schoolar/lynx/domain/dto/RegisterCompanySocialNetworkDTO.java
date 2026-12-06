package com.schoolar.lynx.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.URL;

import java.util.UUID;

@Getter
@Setter
public class RegisterCompanySocialNetworkDTO {

    @NotNull(message = "A rede social é obrigatória")
    private UUID socialNetworkId;

    @NotBlank(message = "A URL é obrigatória")
    @URL(message = "URL inválida")
    @Size(max = 2048)
    private String url;
}