package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.LanguageSkill;
import com.schoolar.lynx.domain.enums.LearningGoal;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LearningProfileDTO {
    @NotNull(message = "Informe o idioma")
    private Language language;

    @NotNull(message = "Informe o seu nível atual")
    private LanguageLevel currentLevel;

    @NotNull(message = "Informe o nível que deseja alcançar")
    private LanguageLevel targetLevel;

    @NotEmpty(message = "Selecione ao menos um objetivo")
    private List<LearningGoal> goals = new ArrayList<>();

    @NotEmpty(message = "Selecione ao menos uma habilidade prioritária")
    private List<LanguageSkill> prioritySkills = new ArrayList<>();

    private List<Certification> certificationInterests = new ArrayList<>();

    @Size(max = 150, message = "O título da meta deve ter no máximo 150 caracteres")
    private String goalTitle;

    private LocalDate goalDate;
}
