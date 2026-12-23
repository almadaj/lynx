package com.schoolar.lynx.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ClassifyQuestionRequestDTO {
    @NotBlank(message = "Enunciado é obrigatório")
    @Size(max = 5000, message = "Enunciado deve ter no máximo 5000 caracteres")
    private String statement;

    @Size(max = 2000, message = "Resposta esperada deve ter no máximo 2000 caracteres")
    private String expectedAnswer;

    @Size(max = 10, message = "Máximo de 10 alternativas")
    private List<@Size(max = 1000, message = "Alternativa deve ter no máximo 1000 caracteres") String> alternatives;
}
