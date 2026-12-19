package com.schoolar.lynx.domain.enums;

public enum TargetAudience {
    CHILDREN("Crianças"),
    TEENAGERS("Adolescentes"),
    ADULTS("Adultos"),
    SENIORS("Terceira idade"),
    CORPORATE("Corporativo");

    private final String description;

    TargetAudience(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
