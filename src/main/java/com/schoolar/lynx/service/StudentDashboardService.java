package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.StudentDashboardDTO;
import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.LearningProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentDashboardService {
    private final LearningProfileRepository learningProfileRepository;

    // Sem perfil de aprendizagem o dashboard é retornado vazio, para o front exibir o convite de preenchimento.
    @Transactional(readOnly = true)
    public StudentDashboardDTO build(User student) {
        return learningProfileRepository.findByUserId(student.getId())
                .map(profile -> StudentDashboardDTO.builder()
                        .currentLevel(profile.getCurrentLevel())
                        .goalTitle(profile.getGoalTitle())
                        .goalDate(profile.getGoalDate())
                        .build())
                .orElseGet(() -> StudentDashboardDTO.builder().build());
    }
}
