package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.LearningProfileDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LearningGoal;
import com.schoolar.lynx.domain.mapper.LearningProfileMapper;
import com.schoolar.lynx.domain.model.LearningProfile;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.security.AuthenticatedUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LearningProfileService {
    private final LearningProfileRepository learningProfileRepository;
    private final AuthenticatedUserService authUserService;

    @Transactional(readOnly = true)
    public LearningProfileDTO findMine() {
        User loggedUser = authUserService.get();

        return learningProfileRepository.findByUserId(loggedUser.getId())
                .map(LearningProfileMapper::toDTO)
                .orElseGet(LearningProfileDTO::new);
    }

    @Transactional
    public LearningProfileDTO updateMine(LearningProfileDTO dto) {
        User loggedUser = authUserService.get();
        validate(dto);

        LearningProfile profile = learningProfileRepository.findByUserId(loggedUser.getId())
                .orElseGet(() -> LearningProfile.builder().user(loggedUser).build());

        String goalTitle = normalize(dto.getGoalTitle());
        validateGoal(goalTitle, dto.getGoalDate(), profile.getGoalDate());

        profile.setLanguage(dto.getLanguage());
        profile.setCurrentLevel(dto.getCurrentLevel());
        profile.setTargetLevel(dto.getTargetLevel());
        replace(profile.getGoals(), dto.getGoals());
        replace(profile.getPrioritySkills(), dto.getPrioritySkills());
        replace(profile.getCertificationInterests(), certificationInterestsOf(dto));
        profile.setGoalTitle(goalTitle);
        profile.setGoalDate(dto.getGoalDate());

        return LearningProfileMapper.toDTO(learningProfileRepository.save(profile));
    }

    // Regras de negócio do perfil de aprendizagem (visibilidade de pacote para os testes).
    void validate(LearningProfileDTO dto) {
        if (dto.getTargetLevel().ordinal() < dto.getCurrentLevel().ordinal()) {
            throw badRequest("O nível desejado não pode ser inferior ao nível atual");
        }

        List<Certification> certifications = certificationInterestsOf(dto);
        if (certifications.isEmpty()) {
            return;
        }

        if (!dto.getGoals().contains(LearningGoal.CERTIFICATION)) {
            throw badRequest("Selecione o objetivo de certificação para informar certificações de interesse");
        }

        for (Certification certification : certifications) {
            if (!certification.belongsTo(dto.getLanguage())) {
                throw badRequest(
                        "A certificação " + certification.getDescription()
                                + " não pertence ao idioma " + dto.getLanguage()
                );
            }

            if (!certification.covers(dto.getTargetLevel())) {
                throw badRequest(
                        "A certificação " + certification.getDescription() + " abrange os níveis "
                                + certification.getMinLevel() + " a " + certification.getMaxLevel()
                                + ", mas o nível desejado é " + dto.getTargetLevel()
                );
            }
        }
    }

    // A data só é checada quando muda, para que uma meta já vencida não impeça editar o resto do perfil.
    void validateGoal(String goalTitle, LocalDate goalDate, LocalDate currentGoalDate) {
        if ((goalTitle == null) != (goalDate == null)) {
            throw badRequest("Informe o título e a data da meta juntos");
        }

        boolean dateChanged = !Objects.equals(goalDate, currentGoalDate);
        if (goalDate != null && dateChanged && goalDate.isBefore(LocalDate.now())) {
            throw badRequest("A data da meta não pode estar no passado");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private List<Certification> certificationInterestsOf(LearningProfileDTO dto) {
        return dto.getCertificationInterests() == null ? List.of() : dto.getCertificationInterests();
    }

    private <E> void replace(Set<E> current, List<E> values) {
        current.clear();
        current.addAll(values);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
