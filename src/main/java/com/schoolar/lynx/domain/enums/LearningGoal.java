package com.schoolar.lynx.domain.enums;

public enum LearningGoal {
    PROFESSIONAL("Profissional"),
    CERTIFICATION("Certificação"),
    ACADEMIC("Acadêmico"),
    TRAVEL("Viagem"),
    CONVERSATION("Conversação"),
    IMMIGRATION("Imigração"),
    PERSONAL("Pessoal");

    private final String description;

    LearningGoal(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
