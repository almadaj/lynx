package com.schoolar.lynx.service;

import com.schoolar.lynx.domain.dto.ManagementDashboardDTO;
import com.schoolar.lynx.domain.enums.Certification;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import com.schoolar.lynx.domain.enums.Role;
import com.schoolar.lynx.repository.CourseClassRepository;
import com.schoolar.lynx.repository.CourseClassStudentRepository;
import com.schoolar.lynx.repository.LearningProfileRepository;
import com.schoolar.lynx.repository.UserCompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

// Todas as métricas são agregadas no banco (COUNT/SUM/GROUP BY), sem carregar entidades.
@Service
@RequiredArgsConstructor
public class ManagementDashboardService {
    private final CourseClassRepository courseClassRepository;
    private final CourseClassStudentRepository courseClassStudentRepository;
    private final UserCompanyRepository userCompanyRepository;
    private final LearningProfileRepository learningProfileRepository;

    @Transactional(readOnly = true)
    public ManagementDashboardDTO build(UUID companyId, Role role) {
        LocalDateTime now = LocalDateTime.now();

        CourseClassRepository.ClassSummary classes = courseClassRepository.summarizeByCompanyId(companyId, now);
        long activeEnrollments = courseClassStudentRepository.countEnrollmentsInActiveClasses(companyId, now);
        Map<Role, Long> membersByRole = toRoleMap(userCompanyRepository.countActiveMembersByRole(companyId));
        Map<LanguageLevel, Long> studentsByLevel = toLevelMap(
                learningProfileRepository.countStudentsByCurrentLevel(companyId),
                LearningProfileRepository.LevelCount::getLevel,
                LearningProfileRepository.LevelCount::getTotal
        );

        return ManagementDashboardDTO.builder()
                .role(role)
                .totalClasses(classes.getTotal())
                .activeClasses(classes.getActive())
                .activeClassesWithoutTeacher(classes.getActiveWithoutTeacher())
                .totalStudents(membersByRole.get(Role.STUDENT))
                .activeTeachers(membersByRole.get(Role.TEACHER) + membersByRole.get(Role.HEADTEACHER))
                .studentsWithoutClass(userCompanyRepository.countActiveStudentsWithoutActiveClass(companyId, now))
                .occupancyRate(occupancyRate(activeEnrollments, classes.getActiveCapacity()))
                .activeClassesByLevel(toLevelMap(
                        courseClassRepository.countActiveByLevel(companyId, now),
                        CourseClassRepository.LevelCount::getLevel,
                        CourseClassRepository.LevelCount::getTotal
                ))
                .studentsByCurrentLevel(studentsByLevel)
                .studentsWithLearningProfile(studentsByLevel.values().stream().mapToLong(Long::longValue).sum())
                .certificationInterests(toCertificationMap(
                        learningProfileRepository.countStudentCertificationInterests(companyId)
                ))
                .build();
    }

    private Double occupancyRate(long enrollments, long capacity) {
        if (capacity == 0) {
            return null;
        }
        return Math.round(enrollments * 1000.0 / capacity) / 10.0;
    }

    private Map<Role, Long> toRoleMap(List<UserCompanyRepository.RoleCount> counts) {
        Map<Role, Long> result = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            result.put(role, 0L);
        }
        counts.forEach(count -> result.put(count.getRole(), count.getTotal()));
        return result;
    }

    private <T> Map<LanguageLevel, Long> toLevelMap(List<T> counts,
                                                    Function<T, LanguageLevel> level,
                                                    Function<T, Long> total) {
        Map<LanguageLevel, Long> result = new EnumMap<>(LanguageLevel.class);
        for (LanguageLevel value : LanguageLevel.values()) {
            result.put(value, 0L);
        }
        counts.forEach(count -> result.put(level.apply(count), total.apply(count)));
        return result;
    }

    private Map<Certification, Long> toCertificationMap(List<LearningProfileRepository.CertificationCount> counts) {
        Map<Certification, Long> result = new LinkedHashMap<>();
        counts.forEach(count -> result.put(count.getCertification(), count.getTotal()));
        return result;
    }
}
