package com.schoolar.lynx.repository;

import com.schoolar.lynx.domain.model.CourseClassSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CourseClassScheduleRepository extends JpaRepository<CourseClassSchedule, UUID> {
    List<CourseClassSchedule> findByCourseClassIdIn(Collection<UUID> courseClassIds);
}
