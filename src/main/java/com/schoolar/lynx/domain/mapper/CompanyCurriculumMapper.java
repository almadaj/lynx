package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.CompanyCurriculumDTO;
import com.schoolar.lynx.domain.dto.LanguageProgramDTO;
import com.schoolar.lynx.domain.model.CompanyCurriculum;
import com.schoolar.lynx.domain.model.LanguageProgram;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class CompanyCurriculumMapper {

    public static CompanyCurriculumDTO toDTO(CompanyCurriculum curriculum) {
        List<LanguageProgramDTO> languages = curriculum.getPrograms().stream()
                .sorted(Comparator.comparing(LanguageProgram::getLanguage))
                .map(CompanyCurriculumMapper::toDTO)
                .collect(Collectors.toCollection(ArrayList::new));

        return new CompanyCurriculumDTO(languages, sorted(curriculum.getTargetAudiences()));
    }

    public static LanguageProgramDTO toDTO(LanguageProgram program) {
        return new LanguageProgramDTO(
                program.getLanguage(),
                sorted(program.getLevels()),
                sorted(program.getCertifications())
        );
    }

    private static <E extends Enum<E>> List<E> sorted(Set<E> values) {
        return values.stream().sorted().collect(Collectors.toCollection(ArrayList::new));
    }
}
