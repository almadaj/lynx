-- =====================================================
-- COMPANY CURRICULUM
-- =====================================================

CREATE TABLE configuracao.company_curriculum (
    id UUID NOT NULL,
    company_id UUID NOT NULL,

    CONSTRAINT pk_company_curriculum PRIMARY KEY (id),
    CONSTRAINT uq_company_curriculum_company UNIQUE (company_id),

    CONSTRAINT fk_company_curriculum_company
        FOREIGN KEY (company_id)
        REFERENCES organizacao.company(id)
);

CREATE TABLE configuracao.company_curriculum_target_audience (
    curriculum_id UUID NOT NULL,
    target_audience VARCHAR(255) NOT NULL,

    CONSTRAINT pk_company_curriculum_target_audience PRIMARY KEY (curriculum_id, target_audience),

    CONSTRAINT chk_company_curriculum_target_audience
        CHECK (
            target_audience IN (
                'CHILDREN',
                'TEENAGERS',
                'ADULTS',
                'SENIORS',
                'CORPORATE'
            )
        ),

    CONSTRAINT fk_company_curriculum_target_audience_curriculum
        FOREIGN KEY (curriculum_id)
        REFERENCES configuracao.company_curriculum(id)
        ON DELETE CASCADE
);

-- =====================================================
-- LANGUAGE PROGRAM
-- =====================================================

CREATE TABLE configuracao.language_program (
    id UUID NOT NULL,
    curriculum_id UUID NOT NULL,
    language VARCHAR(255) NOT NULL,

    CONSTRAINT pk_language_program PRIMARY KEY (id),
    CONSTRAINT uq_language_program_curriculum_language UNIQUE (curriculum_id, language),

    CONSTRAINT chk_language_program_language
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

    CONSTRAINT fk_language_program_curriculum
        FOREIGN KEY (curriculum_id)
        REFERENCES configuracao.company_curriculum(id)
        ON DELETE CASCADE
);

CREATE TABLE configuracao.language_program_level (
    language_program_id UUID NOT NULL,
    level VARCHAR(255) NOT NULL,

    CONSTRAINT pk_language_program_level PRIMARY KEY (language_program_id, level),

    CONSTRAINT chk_language_program_level
        CHECK (level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),

    CONSTRAINT fk_language_program_level_program
        FOREIGN KEY (language_program_id)
        REFERENCES configuracao.language_program(id)
        ON DELETE CASCADE
);

CREATE TABLE configuracao.language_program_certification (
    language_program_id UUID NOT NULL,
    certification VARCHAR(255) NOT NULL,

    CONSTRAINT pk_language_program_certification PRIMARY KEY (language_program_id, certification),

    CONSTRAINT chk_language_program_certification
        CHECK (
            certification IN (
                'TOEFL',
                'IELTS',
                'TOEIC',
                'CAMBRIDGE',
                'DELE',
                'SIELE',
                'DELF',
                'DALF',
                'TCF',
                'GOETHE',
                'CELI',
                'CILS',
                'CELPE_BRAS',
                'CNAVT',
                'NT2'
            )
        ),

    CONSTRAINT fk_language_program_certification_program
        FOREIGN KEY (language_program_id)
        REFERENCES configuracao.language_program(id)
        ON DELETE CASCADE
);
