package com.schoolar.lynx.domain.enums;

public enum LanguageSkill {
    READING("Leitura"),
    WRITING("Escrita"),
    LISTENING("Compreensão auditiva"),
    SPEAKING("Fala");

    private final String description;

    LanguageSkill(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
