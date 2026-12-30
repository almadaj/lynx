-- Horários semanais recorrentes da turma (ex.: terça 18:00–19:30 e quinta 19:00–20:30).
-- Hora local da instituição, sem fuso, como start_date/end_date de course_class.

CREATE TABLE academico.course_class_schedule (
    id UUID NOT NULL,
    course_class_id UUID NOT NULL,
    day_of_week VARCHAR(10) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,

    CONSTRAINT pk_course_class_schedule PRIMARY KEY (id),

    CONSTRAINT fk_course_class_schedule_class
        FOREIGN KEY (course_class_id)
        REFERENCES academico.course_class(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_course_class_schedule_day
        CHECK (
            day_of_week IN (
                'MONDAY',
                'TUESDAY',
                'WEDNESDAY',
                'THURSDAY',
                'FRIDAY',
                'SATURDAY',
                'SUNDAY'
            )
        ),

    CONSTRAINT chk_course_class_schedule_time
        CHECK (end_time > start_time),

    CONSTRAINT uk_course_class_schedule_slot
        UNIQUE (course_class_id, day_of_week, start_time)
);
