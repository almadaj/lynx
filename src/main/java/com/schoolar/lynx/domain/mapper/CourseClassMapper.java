package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.CourseClassScheduleDTO;
import com.schoolar.lynx.domain.dto.CourseClassSummaryDTO;
import com.schoolar.lynx.domain.dto.TeacherSummaryDTO;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.CourseClassSchedule;
import com.schoolar.lynx.domain.model.User;

import java.util.Comparator;
import java.util.List;

public class CourseClassMapper {

    public static CourseClassSummaryDTO toSummaryDTO(
            CourseClass courseClass,
            long studentCount,
            List<CourseClassSchedule> schedules
    ) {
        CourseClassSummaryDTO dto = new CourseClassSummaryDTO();
        dto.setId(courseClass.getId());
        dto.setName(courseClass.getName());
        dto.setLevel(courseClass.getLevel());
        dto.setLanguage(courseClass.getLanguage());
        dto.setMaxStudents(courseClass.getMaxStudents());
        dto.setCompanyId(courseClass.getCompany().getId());
        dto.setStartDate(courseClass.getStartDate());
        dto.setEndDate(courseClass.getEndDate());
        dto.setCreatedAt(courseClass.getCreatedAt());
        dto.setUpdatedAt(courseClass.getUpdatedAt());
        dto.setTeacher(toTeacherSummaryDTO(courseClass.getTeacher()));
        dto.setStudentCount(studentCount);
        dto.setSchedules(toScheduleDTOs(schedules));
        return dto;
    }

    // Ordena em Java: no banco day_of_week é texto e ficaria em ordem alfabética.
    public static List<CourseClassScheduleDTO> toScheduleDTOs(List<CourseClassSchedule> schedules) {
        return schedules.stream()
                .sorted(Comparator.comparing(CourseClassSchedule::getDayOfWeek)
                        .thenComparing(CourseClassSchedule::getStartTime))
                .map(schedule -> new CourseClassScheduleDTO(
                        schedule.getDayOfWeek(),
                        schedule.getStartTime(),
                        schedule.getEndTime()
                ))
                .toList();
    }

    private static TeacherSummaryDTO toTeacherSummaryDTO(User teacher) {
        if (teacher == null) return null;

        TeacherSummaryDTO dto = new TeacherSummaryDTO();
        dto.setId(teacher.getId());
        dto.setName(teacher.getName());
        return dto;
    }
}
