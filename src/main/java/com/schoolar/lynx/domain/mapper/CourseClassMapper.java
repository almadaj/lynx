package com.schoolar.lynx.domain.mapper;

import com.schoolar.lynx.domain.dto.CourseClassSummaryDTO;
import com.schoolar.lynx.domain.dto.TeacherSummaryDTO;
import com.schoolar.lynx.domain.model.CourseClass;
import com.schoolar.lynx.domain.model.User;

public class CourseClassMapper {

    public static CourseClassSummaryDTO toSummaryDTO(CourseClass courseClass, long studentCount) {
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
        return dto;
    }

    private static TeacherSummaryDTO toTeacherSummaryDTO(User teacher) {
        if (teacher == null) return null;

        TeacherSummaryDTO dto = new TeacherSummaryDTO();
        dto.setId(teacher.getId());
        dto.setName(teacher.getName());
        return dto;
    }
}
