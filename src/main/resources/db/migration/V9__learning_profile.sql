-- =====================================================
-- LEARNING PROFILE
-- =====================================================

CREATE TABLE academico.learning_profile (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    language VARCHAR(255) NOT NULL,
    current_level VARCHAR(255) NOT NULL,
    target_level VARCHAR(255) NOT NULL,
    assessed_level VARCHAR(255),
    goal_title VARCHAR(150),
    goal_date DATE,

    CONSTRAINT pk_learning_profile PRIMARY KEY (id),
    CONSTRAINT uq_learning_profile_user UNIQUE (user_id),

    CONSTRAINT chk_learning_profile_language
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

    CONSTRAINT chk_learning_profile_current_level
        CHECK (current_level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),

    CONSTRAINT chk_learning_profile_target_level
        CHECK (target_level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),

    CONSTRAINT chk_learning_profile_assessed_level
        CHECK (assessed_level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')),

    CONSTRAINT chk_learning_profile_goal_title_and_date
        CHECK ((goal_title IS NULL) = (goal_date IS NULL)),

    CONSTRAINT fk_learning_profile_user
        FOREIGN KEY (user_id)
        REFERENCES seguranca.users(id)
);

CREATE TABLE academico.learning_profile_goal (
    learning_profile_id UUID NOT NULL,
    goal VARCHAR(255) NOT NULL,

    CONSTRAINT pk_learning_profile_goal PRIMARY KEY (learning_profile_id, goal),

    CONSTRAINT chk_learning_profile_goal
        CHECK (
            goal IN (
                'PROFESSIONAL',
                'CERTIFICATION',
                'ACADEMIC',
                'TRAVEL',
                'CONVERSATION',
                'IMMIGRATION',
                'PERSONAL'
            )
        ),

    CONSTRAINT fk_learning_profile_goal_profile
        FOREIGN KEY (learning_profile_id)
        REFERENCES academico.learning_profile(id)
        ON DELETE CASCADE
);

CREATE TABLE academico.learning_profile_skill (
    learning_profile_id UUID NOT NULL,
    skill VARCHAR(255) NOT NULL,

    CONSTRAINT pk_learning_profile_skill PRIMARY KEY (learning_profile_id, skill),

    CONSTRAINT chk_learning_profile_skill
        CHECK (skill IN ('READING', 'WRITING', 'LISTENING', 'SPEAKING')),

    CONSTRAINT fk_learning_profile_skill_profile
        FOREIGN KEY (learning_profile_id)
        REFERENCES academico.learning_profile(id)
        ON DELETE CASCADE
);

CREATE TABLE academico.learning_profile_certification (
    learning_profile_id UUID NOT NULL,
    certification VARCHAR(255) NOT NULL,

    CONSTRAINT pk_learning_profile_certification PRIMARY KEY (learning_profile_id, certification),

    CONSTRAINT chk_learning_profile_certification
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

    CONSTRAINT fk_learning_profile_certification_profile
        FOREIGN KEY (learning_profile_id)
        REFERENCES academico.learning_profile(id)
        ON DELETE CASCADE
);
