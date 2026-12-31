-- =====================================================
-- QUESTION ASSIGNMENT
-- Lista de questões que o professor indica para uma turma, com período de disponibilidade.
-- Horários em hora local da instituição, sem fuso, como em course_class.
-- =====================================================
CREATE TABLE academico.question_assignment (
    id UUID NOT NULL,
    course_class_id UUID NOT NULL,
    company_id UUID NOT NULL,
    author_id UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    available_from TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    -- Nulo: sem prazo próprio, a lista encerra junto com a turma.
    available_until TIMESTAMP(6) WITHOUT TIME ZONE,
    correction_mode VARCHAR(20) NOT NULL,
    max_score NUMERIC(5,2),
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    deleted_at TIMESTAMP(6) WITHOUT TIME ZONE,

    CONSTRAINT pk_question_assignment PRIMARY KEY (id),

    CONSTRAINT chk_question_assignment_correction_mode
        CHECK (correction_mode IN ('IMMEDIATE', 'AT_END')),

    CONSTRAINT chk_question_assignment_period
        CHECK (available_until IS NULL OR available_until > available_from),

    CONSTRAINT chk_question_assignment_max_score
        CHECK (max_score IS NULL OR max_score > 0),

    CONSTRAINT fk_question_assignment_course_class
        FOREIGN KEY (course_class_id)
        REFERENCES academico.course_class(id),

    CONSTRAINT fk_question_assignment_company
        FOREIGN KEY (company_id)
        REFERENCES organizacao.company(id),

    CONSTRAINT fk_question_assignment_author
        FOREIGN KEY (author_id)
        REFERENCES seguranca.users(id)
);

CREATE INDEX idx_question_assignment_course_class
    ON academico.question_assignment (course_class_id);

-- =====================================================
-- QUESTION ASSIGNMENT ITEM
-- Cópia da questão no momento em que entrou na lista: edições no banco não alteram a lista.
-- =====================================================
CREATE TABLE academico.question_assignment_item (
    id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    source_question_id UUID NOT NULL,
    item_order INTEGER NOT NULL,
    question_type VARCHAR(30) NOT NULL,
    header TEXT,
    body TEXT,
    footer TEXT,
    expected_answer TEXT,

    CONSTRAINT pk_question_assignment_item PRIMARY KEY (id),

    CONSTRAINT chk_question_assignment_item_order
        CHECK (item_order >= 1),

    CONSTRAINT chk_question_assignment_item_type
        CHECK (question_type IN ('MULTIPLE_CHOICE', 'ESSAY_QUESTION')),

    CONSTRAINT uk_question_assignment_item_order
        UNIQUE (assignment_id, item_order),

    CONSTRAINT fk_question_assignment_item_assignment
        FOREIGN KEY (assignment_id)
        REFERENCES academico.question_assignment(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_question_assignment_item_question
        FOREIGN KEY (source_question_id)
        REFERENCES academico.question(id)
);

-- =====================================================
-- QUESTION ASSIGNMENT ITEM ALTERNATIVE
-- =====================================================
CREATE TABLE academico.question_assignment_item_alternative (
    id UUID NOT NULL,
    item_id UUID NOT NULL,
    alt_order INTEGER NOT NULL,
    alternative_text TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL,

    CONSTRAINT pk_question_assignment_item_alternative PRIMARY KEY (id),

    CONSTRAINT uk_question_assignment_item_alternative_order
        UNIQUE (item_id, alt_order),

    CONSTRAINT fk_question_assignment_item_alternative_item
        FOREIGN KEY (item_id)
        REFERENCES academico.question_assignment_item(id)
        ON DELETE CASCADE
);

-- =====================================================
-- QUESTION ASSIGNMENT ATTEMPT
-- Uma tentativa por aluno em cada lista.
-- =====================================================
CREATE TABLE academico.question_assignment_attempt (
    id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    student_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    submitted_at TIMESTAMP(6) WITHOUT TIME ZONE,
    correct_count INTEGER NOT NULL DEFAULT 0,
    total_count INTEGER NOT NULL,
    score NUMERIC(5,2),
    general_comment TEXT,
    reviewer_id UUID,
    reviewed_at TIMESTAMP(6) WITHOUT TIME ZONE,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,

    CONSTRAINT pk_question_assignment_attempt PRIMARY KEY (id),

    CONSTRAINT chk_question_assignment_attempt_status
        CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'GRADED')),

    CONSTRAINT uk_question_assignment_attempt_student
        UNIQUE (assignment_id, student_id),

    CONSTRAINT fk_question_assignment_attempt_assignment
        FOREIGN KEY (assignment_id)
        REFERENCES academico.question_assignment(id),

    CONSTRAINT fk_question_assignment_attempt_student
        FOREIGN KEY (student_id)
        REFERENCES seguranca.users(id),

    CONSTRAINT fk_question_assignment_attempt_reviewer
        FOREIGN KEY (reviewer_id)
        REFERENCES seguranca.users(id)
);

CREATE INDEX idx_question_assignment_attempt_student
    ON academico.question_assignment_attempt (student_id);

-- =====================================================
-- QUESTION ASSIGNMENT ANSWER
-- is_correct nulo: ainda não corrigida (questão aberta aguardando o professor ou lista não enviada).
-- =====================================================
CREATE TABLE academico.question_assignment_answer (
    id UUID NOT NULL,
    attempt_id UUID NOT NULL,
    item_id UUID NOT NULL,
    selected_alternative_id UUID,
    text_answer TEXT,
    is_correct BOOLEAN,
    teacher_comment TEXT,
    answered_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    reviewer_id UUID,
    reviewed_at TIMESTAMP(6) WITHOUT TIME ZONE,

    CONSTRAINT pk_question_assignment_answer PRIMARY KEY (id),

    CONSTRAINT uk_question_assignment_answer_item
        UNIQUE (attempt_id, item_id),

    CONSTRAINT fk_question_assignment_answer_attempt
        FOREIGN KEY (attempt_id)
        REFERENCES academico.question_assignment_attempt(id),

    CONSTRAINT fk_question_assignment_answer_item
        FOREIGN KEY (item_id)
        REFERENCES academico.question_assignment_item(id),

    CONSTRAINT fk_question_assignment_answer_alternative
        FOREIGN KEY (selected_alternative_id)
        REFERENCES academico.question_assignment_item_alternative(id),

    CONSTRAINT fk_question_assignment_answer_reviewer
        FOREIGN KEY (reviewer_id)
        REFERENCES seguranca.users(id)
);
