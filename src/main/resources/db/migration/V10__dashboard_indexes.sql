-- PostgreSQL não indexa chaves estrangeiras automaticamente.
-- Índices para as consultas filtradas por instituição (dashboard e listagens de turmas/membros).

-- A unique (user_id, company_id) não atende filtros que começam por company_id.
CREATE INDEX idx_user_company_company_role
    ON seguranca.user_company (company_id, role);

CREATE INDEX idx_course_class_company_id
    ON academico.course_class (company_id);

CREATE INDEX idx_course_class_student_course_class_id
    ON academico.course_class_student (course_class_id);

CREATE INDEX idx_course_class_student_student_id
    ON academico.course_class_student (student_id);

-- Atende filtros por professor isolado e por professor dentro da instituição.
CREATE INDEX idx_course_class_teacher_company
    ON academico.course_class (teacher_id, company_id);

-- Questões do autor e questões institucionais (privacy = 1) dentro da instituição.
CREATE INDEX idx_question_company_author
    ON academico.question (company_id, author_id);

CREATE INDEX idx_question_company_privacy
    ON academico.question (company_id, privacy);
