package com.schoolar.lynx.domain.dto;

import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.LanguageLevel;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class CourseClassUpdateDTO {
    private String name;
    private LanguageLevel level;
    private Language language;
    private Integer maxStudents;
    private UUID teacherId;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    // null mantém os horários atuais; uma lista (mesmo vazia) substitui todos.
    private List<@Valid CourseClassScheduleDTO> schedules;
}
