package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.TargetAudience;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CompanyCurriculumDTO {
    @Valid
    @NotEmpty(message = "Selecione ao menos um idioma")
    private List<LanguageProgramDTO> languages = new ArrayList<>();

    @NotEmpty(message = "Selecione ao menos um público-alvo")
    private List<TargetAudience> targetAudiences = new ArrayList<>();
}
