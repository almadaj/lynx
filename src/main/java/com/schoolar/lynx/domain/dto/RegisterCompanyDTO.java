package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.utils.validations.cnpj.ValidCnpj;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.Email;

import java.util.List;

@Getter
@Setter
public class RegisterCompanyDTO {

    @NotBlank
    @Size(max = 150)
    private String publicName;

    @NotBlank
    @Size(max = 400)
    private String companyName;

    @NotBlank
    @Email(message = "Email inválido")
    @Size(max = 255)
    private String email;

    @Size(max = 30)
    private String phone;

    @NotBlank
    @ValidCnpj
    private String cnpj;

    private String address;

    private boolean hasOnlineClass;

    @Valid
    private List<RegisterCompanySocialNetworkDTO> socialNetworks;
}
