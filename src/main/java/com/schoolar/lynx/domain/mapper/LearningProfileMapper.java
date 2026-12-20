package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.LearningProfileDTO;
import com.schoolar.lynx.domain.model.LearningProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class LearningProfileMapper {

    public static LearningProfileDTO toDTO(LearningProfile profile) {
        return new LearningProfileDTO(
                profile.getLanguage(),
                profile.getCurrentLevel(),
                profile.getTargetLevel(),
                sorted(profile.getGoals()),
                sorted(profile.getPrioritySkills()),
                sorted(profile.getCertificationInterests()),
                profile.getGoalTitle(),
                profile.getGoalDate()
        );
    }

    private static <E extends Enum<E>> List<E> sorted(Set<E> values) {
        return values.stream().sorted().collect(Collectors.toCollection(ArrayList::new));
    }
}
