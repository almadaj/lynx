-- =====================================================
-- ESSAY BASE TEXT
-- Texto de base da redação: o professor cadastra, o aluno lê e escreve a partir dele.
-- =====================================================
CREATE TABLE academico.essay_base_text (
    id UUID NOT NULL,
    author_id UUID NOT NULL,
    company_id UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    instructions TEXT NOT NULL,
    category VARCHAR(50) NOT NULL,
    language VARCHAR(50) NOT NULL,
    recommended_level VARCHAR(10) NOT NULL,
    min_word_count INTEGER NOT NULL,
    privacy INTEGER NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    deleted_at TIMESTAMP(6) WITHOUT TIME ZONE,

    CONSTRAINT pk_essay_base_text PRIMARY KEY (id),

    CONSTRAINT chk_essay_base_text_privacy
        CHECK (privacy >= 0 AND privacy <= 2),

    CONSTRAINT chk_essay_base_text_min_word_count
        CHECK (min_word_count >= 0),

    CONSTRAINT chk_essay_base_text_category
        CHECK (
            category IN (
                'DAILY_LIFE',
                'GAMES',
                'SPORTS',
                'INTERNATIONAL_POLITICS',
                'CONFLICTS',
                'TECHNOLOGY',
                'ENVIRONMENT',
                'EDUCATION',
                'CULTURE',
                'HEALTH'
            )
        ),

    CONSTRAINT chk_essay_base_text_language
        CHECK (
            language IN (
                'ENGLISH',
                'SPANISH',
                'FRENCH',
                'GERMAN',
                'ITALIAN',
                'PORTUGUESE',
                'DUTCH',
                'ARABIC'
            )
        ),

    CONSTRAINT chk_essay_base_text_recommended_level
        CHECK (recommended_level IN ('A1_A2', 'B1_B2', 'C1_C2')),

    CONSTRAINT fk_essay_base_text_author
        FOREIGN KEY (author_id)
        REFERENCES seguranca.users(id),

    CONSTRAINT fk_essay_base_text_company
        FOREIGN KEY (company_id)
        REFERENCES organizacao.company(id)
);

-- Textos institucionais (privacy = 1) da instituição e textos do autor.
CREATE INDEX idx_essay_base_text_company_privacy
    ON academico.essay_base_text (company_id, privacy);

CREATE INDEX idx_essay_base_text_author
    ON academico.essay_base_text (author_id);

-- =====================================================
-- ESSAY CORRECTION
-- Uma linha por tentativa. O resultado da IA não é editado; a revisão do professor
-- fica em colunas próprias e não sobrescreve ai_score.
-- =====================================================
CREATE TABLE academico.essay_correction (
    id UUID NOT NULL,
    student_id UUID NOT NULL,
    base_text_id UUID NOT NULL,
    -- Instituição pela qual o aluno enviou; nula para aluno sem vínculo.
    company_id UUID,
    attempt_number INTEGER NOT NULL,
    profile_code VARCHAR(50) NOT NULL,
    profile_version INTEGER NOT NULL,
    language VARCHAR(50) NOT NULL,
    feedback_language VARCHAR(50) NOT NULL,
    target_level VARCHAR(10),
    achieved_level VARCHAR(10),
    text TEXT NOT NULL,
    word_count INTEGER NOT NULL,
    ai_score NUMERIC(5, 2) NOT NULL,
    score NUMERIC(5, 2) NOT NULL,
    max_score NUMERIC(5, 2) NOT NULL,
    eliminatory BOOLEAN NOT NULL,
    criteria JSONB NOT NULL,
    errors JSONB NOT NULL,
    revision_suggestions JSONB NOT NULL,
    general_feedback TEXT NOT NULL,
    corrected_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'NOT_REQUESTED',
    review_requested_at TIMESTAMP(6) WITHOUT TIME ZONE,
    reviewer_id UUID,
    reviewed_at TIMESTAMP(6) WITHOUT TIME ZONE,
    teacher_review JSONB,

    CONSTRAINT pk_essay_correction PRIMARY KEY (id),

    CONSTRAINT uk_essay_correction_attempt
        UNIQUE (student_id, base_text_id, attempt_number),

    CONSTRAINT chk_essay_correction_attempt_number
        CHECK (attempt_number >= 1),

    CONSTRAINT chk_essay_correction_review_status
        CHECK (review_status IN ('NOT_REQUESTED', 'REQUESTED', 'REVIEWED')),

    CONSTRAINT chk_essay_correction_language
        CHECK (
            language IN (
                'ENGLISH',
                'SPANISH',
                'FRENCH',
                'GERMAN',
                'ITALIAN',
                'PORTUGUESE',
                'DUTCH',
                'ARABIC'
            )
        ),

    CONSTRAINT chk_essay_correction_feedback_language
        CHECK (
            feedback_language IN (
                'ENGLISH',
                'SPANISH',
                'FRENCH',
                'GERMAN',
                'ITALIAN',
                'PORTUGUESE',
                'DUTCH',
                'ARABIC'
            )
        ),

    CONSTRAINT fk_essay_correction_student
        FOREIGN KEY (student_id)
        REFERENCES seguranca.users(id),

    CONSTRAINT fk_essay_correction_base_text
        FOREIGN KEY (base_text_id)
        REFERENCES academico.essay_base_text(id),

    CONSTRAINT fk_essay_correction_company
        FOREIGN KEY (company_id)
        REFERENCES organizacao.company(id),

    CONSTRAINT fk_essay_correction_reviewer
        FOREIGN KEY (reviewer_id)
        REFERENCES seguranca.users(id)
);

-- Cota mensal do aluno (contagem por período).
CREATE INDEX idx_essay_correction_student_corrected_at
    ON academico.essay_correction (student_id, corrected_at);

-- Fila de correções da instituição, filtrada por situação.
CREATE INDEX idx_essay_correction_company_review_status
    ON academico.essay_correction (company_id, review_status);
