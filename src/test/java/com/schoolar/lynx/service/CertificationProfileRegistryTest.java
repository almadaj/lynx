package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.model.CertificationProfile;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CertificationProfileRegistryTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void shouldLoadBundledProfiles() {
        CertificationProfileRegistry registry = new CertificationProfileRegistry(objectMapper);

        List<String> codes = registry.findAllActive().stream().map(CertificationProfile::code).toList();

        assertTrue(codes.containsAll(List.of("DELF_B1", "DELF_B2", "DALF_C1", "DALF_C2")));

        CertificationProfile delfB2 = registry.findActive("DELF_B2").orElseThrow();
        assertEquals(Language.FRENCH, delfB2.language());
        assertEquals(LanguageLevel.B2, delfB2.targetLevel());
        assertEquals(25, delfB2.maxScore());
        assertEquals(5, delfB2.criteria().size());
        assertEquals(250, delfB2.tasks().getFirst().minWordCount());
    }

    @Test
    void shouldSupportProfilesThatAreNotDelf() {
        // Perfil fictício: 3 tarefas, nota de 0 a 20 e nível definido por faixa
        CertificationProfileRegistry registry =
                new CertificationProfileRegistry(objectMapper, "classpath*:essay-test/valid/*.json");

        CertificationProfile profile = registry.findActive("FICTITIOUS_TP").orElseThrow();

        assertEquals(1, profile.version());
        assertEquals(3, profile.tasks().size());
        assertEquals(20, profile.maxScore());
        assertNull(profile.targetLevel());
        assertEquals(3, profile.levelBands().size());
    }

    @Test
    void shouldKeepInactiveVersionsForOldCorrections() {
        CertificationProfileRegistry registry =
                new CertificationProfileRegistry(objectMapper, "classpath*:essay-test/valid/*.json");

        assertTrue(registry.find("FICTITIOUS_TP", 0).isPresent());
        assertEquals(1, registry.findAllActive().size());
    }

    @Test
    void shouldFailWhenCriteriaDoNotSumToMaxScore() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new CertificationProfileRegistry(objectMapper, "classpath*:essay-test/invalid-sum/*.json"));

        assertTrue(ex.getMessage().contains("soma dos critérios"));
    }

    @Test
    void shouldFailWhenTwoVersionsAreActive() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new CertificationProfileRegistry(objectMapper, "classpath*:essay-test/two-active/*.json"));

        assertTrue(ex.getMessage().contains("mais de uma versão ativa"));
    }
}
