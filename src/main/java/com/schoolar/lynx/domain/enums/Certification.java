package com.schoolar.lynx.domain.enums;

/**
 * Certificações de proficiência reconhecidas, cada uma ligada a um único idioma e a
 * uma faixa de níveis do QECR (CEFR) que ela atesta.
 */
public enum Certification {
    TOEFL("TOEFL", Language.ENGLISH, LanguageLevel.B1, LanguageLevel.C2),
    IELTS("IELTS", Language.ENGLISH, LanguageLevel.B1, LanguageLevel.C2),
    TOEIC("TOEIC", Language.ENGLISH, LanguageLevel.B1, LanguageLevel.C2),
    CAMBRIDGE("Cambridge English", Language.ENGLISH, LanguageLevel.A2, LanguageLevel.C2),
    DELE("DELE", Language.SPANISH, LanguageLevel.A1, LanguageLevel.C2),
    SIELE("SIELE", Language.SPANISH, LanguageLevel.A1, LanguageLevel.C1),
    DELF("DELF", Language.FRENCH, LanguageLevel.A1, LanguageLevel.B2),
    DALF("DALF", Language.FRENCH, LanguageLevel.C1, LanguageLevel.C2),
    TCF("TCF", Language.FRENCH, LanguageLevel.A1, LanguageLevel.C2),
    GOETHE("Goethe-Zertifikat", Language.GERMAN, LanguageLevel.A1, LanguageLevel.C2),
    CELI("CELI", Language.ITALIAN, LanguageLevel.A1, LanguageLevel.C2),
    CILS("CILS", Language.ITALIAN, LanguageLevel.A1, LanguageLevel.C2),
    CELPE_BRAS("Celpe-Bras", Language.PORTUGUESE, LanguageLevel.B1, LanguageLevel.C2),
    CNAVT("CNaVT", Language.DUTCH, LanguageLevel.A2, LanguageLevel.C1),
    NT2("Staatsexamen NT2", Language.DUTCH, LanguageLevel.B1, LanguageLevel.B2);

    private final String description;
    private final Language language;
    private final LanguageLevel minLevel;
    private final LanguageLevel maxLevel;

    Certification(String description, Language language, LanguageLevel minLevel, LanguageLevel maxLevel) {
        this.description = description;
        this.language = language;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
    }

    public String getDescription() {
        return description;
    }

    public Language getLanguage() {
        return language;
    }

    public LanguageLevel getMinLevel() {
        return minLevel;
    }

    public LanguageLevel getMaxLevel() {
        return maxLevel;
    }

    public boolean belongsTo(Language language) {
        return this.language == language;
    }

    public boolean covers(LanguageLevel level) {
        return level.ordinal() >= minLevel.ordinal() && level.ordinal() <= maxLevel.ordinal();
    }
}
