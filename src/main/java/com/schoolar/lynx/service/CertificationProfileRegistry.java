package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.enums.EssayScoringMode;
import com.schoolar.lynx.domain.model.CertificationProfile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/**
 * Perfis de certificação (grades de correção) carregados dos arquivos JSON na inicialização.
 * Um perfil inconsistente impede a aplicação de subir, para não gerar notas erradas.
 */
@Component
public class CertificationProfileRegistry {

    static final String DEFAULT_LOCATION = "classpath*:essay/profiles/*.json";

    private final Map<String, CertificationProfile> byCodeAndVersion;
    private final Map<String, CertificationProfile> activeByCode;

    @Autowired
    public CertificationProfileRegistry(ObjectMapper objectMapper) {
        this(objectMapper, DEFAULT_LOCATION);
    }

    CertificationProfileRegistry(ObjectMapper objectMapper, String location) {
        Map<String, CertificationProfile> all = new LinkedHashMap<>();
        Map<String, CertificationProfile> active = new LinkedHashMap<>();

        for (CertificationProfile profile : load(objectMapper, location)) {
            validate(profile);

            if (all.putIfAbsent(key(profile.code(), profile.version()), profile) != null) {
                throw invalid(profile, "código e versão duplicados");
            }
            if (profile.active() && active.putIfAbsent(profile.code(), profile) != null) {
                throw invalid(profile, "mais de uma versão ativa");
            }
        }

        this.byCodeAndVersion = Map.copyOf(all);
        this.activeByCode = Collections.unmodifiableMap(active);
    }

    public Optional<CertificationProfile> findActive(String code) {
        return Optional.ofNullable(activeByCode.get(code));
    }

    public Optional<CertificationProfile> find(String code, int version) {
        return Optional.ofNullable(byCodeAndVersion.get(key(code, version)));
    }

    public List<CertificationProfile> findAllActive() {
        return List.copyOf(activeByCode.values());
    }

    private static List<CertificationProfile> load(ObjectMapper objectMapper, String location) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(location);
            Arrays.sort(resources, Comparator.comparing(Resource::getDescription));

            List<CertificationProfile> profiles = new ArrayList<>();
            for (Resource resource : resources) {
                try (InputStream input = resource.getInputStream()) {
                    profiles.add(objectMapper.readValue(input, CertificationProfile.class));
                }
            }
            return profiles;
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível ler os perfis de certificação em " + location, ex);
        }
    }

    private static void validate(CertificationProfile profile) {
        if (isBlank(profile.code()) || isBlank(profile.label()) || profile.language() == null
                || profile.scoring() == null || isBlank(profile.examinerRole())) {
            throw invalid(profile, "campos obrigatórios ausentes");
        }
        if (profile.maxScore() <= 0 || profile.scoreStep() <= 0) {
            throw invalid(profile, "maxScore e scoreStep devem ser positivos");
        }
        if (profile.eliminatoryBelow() != null
                && (profile.eliminatoryBelow() < 0 || profile.eliminatoryBelow() > profile.maxScore())) {
            throw invalid(profile, "eliminatoryBelow fora da escala");
        }
        if (profile.tasks() == null || profile.tasks().isEmpty()) {
            throw invalid(profile, "sem tarefas");
        }
        if (profile.criteria() == null || profile.criteria().isEmpty()) {
            throw invalid(profile, "sem critérios");
        }

        Set<String> taskCodes = new HashSet<>();
        for (CertificationProfile.Task task : profile.tasks()) {
            if (isBlank(task.code()) || !taskCodes.add(task.code())) {
                throw invalid(profile, "código de tarefa vazio ou duplicado");
            }
        }

        Set<String> criterionCodes = new HashSet<>();
        double criteriaTotal = 0;
        for (CertificationProfile.Criterion criterion : profile.criteria()) {
            if (isBlank(criterion.code()) || !criterionCodes.add(criterion.code())) {
                throw invalid(profile, "código de critério vazio ou duplicado");
            }
            if (criterion.taskCode() != null && !taskCodes.contains(criterion.taskCode())) {
                throw invalid(profile, "critério " + criterion.code() + " aponta para tarefa inexistente");
            }
            if (criterion.maxScore() <= 0) {
                throw invalid(profile, "critério " + criterion.code() + " sem nota máxima");
            }
            criteriaTotal += criterion.maxScore();
        }

        if (profile.scoring() == EssayScoringMode.SUM && Math.abs(criteriaTotal - profile.maxScore()) > 0.001) {
            throw invalid(profile, "a soma dos critérios difere de maxScore");
        }

        boolean hasBands = profile.levelBands() != null && !profile.levelBands().isEmpty();
        if (profile.targetLevel() == null && !hasBands) {
            throw invalid(profile, "sem targetLevel nem levelBands");
        }
    }

    private static IllegalStateException invalid(CertificationProfile profile, String reason) {
        return new IllegalStateException("Perfil de certificação inválido (" + profile.code() + " v"
                + profile.version() + "): " + reason);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String key(String code, int version) {
        return code + "#" + version;
    }
}
