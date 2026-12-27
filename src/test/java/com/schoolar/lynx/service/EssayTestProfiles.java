package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.EssayScoringMode;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.CertificationProfile;

import java.util.List;

final class EssayTestProfiles {

    static final String TASK = "ESSAY";

    private EssayTestProfiles() {
    }

    static CertificationProfile delfB2() {
        return new CertificationProfile(
                "DELF_B2", 1, true, "DELF", "DELF B2",
                Language.FRENCH, LanguageLevel.B2, EssayScoringMode.SUM,
                25, 0.5, 5.0, List.of(),
                "Você é um examinador do DELF B2.",
                List.of(new CertificationProfile.Task(TASK, "Production écrite", 250, null)),
                List.of(
                        criterion("TASK_COMPLETION"),
                        criterion("COHERENCE_COHESION"),
                        criterion("SOCIOLINGUISTIC"),
                        criterion("LEXICON"),
                        criterion("MORPHOSYNTAX")
                )
        );
    }

    static CertificationProfile globalWithBands() {
        return new CertificationProfile(
                "GLOBAL_TP", 1, true, "TEST", "Global",
                Language.FRENCH, null, EssayScoringMode.GLOBAL,
                20, 1, null,
                List.of(
                        new CertificationProfile.LevelBand(LanguageLevel.B1, 10),
                        new CertificationProfile.LevelBand(LanguageLevel.B2, 16)
                ),
                "Você é um examinador.",
                List.of(new CertificationProfile.Task(TASK, "Tarefa", null, null)),
                List.of(new CertificationProfile.Criterion("GLOBAL", null, "Global", 20, "d"))
        );
    }

    private static CertificationProfile.Criterion criterion(String code) {
        return new CertificationProfile.Criterion(code, null, code, 5, "descritor");
    }
}
