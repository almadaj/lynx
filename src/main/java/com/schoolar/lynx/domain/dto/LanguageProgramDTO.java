package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class LanguageProgramDTO {
    @NotNull(message = "Informe o idioma")
    private Language language;

    @NotEmpty(message = "Selecione ao menos um nível")
    private List<LanguageLevel> levels = new ArrayList<>();

    private List<Certification> certifications = new ArrayList<>();
}
