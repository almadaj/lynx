-- =====================================================
-- LANGUAGE PROGRAM CERTIFICATION: adiciona TOEIC e TCF
-- =====================================================

ALTER TABLE configuracao.language_program_certification
    DROP CONSTRAINT chk_language_program_certification;

ALTER TABLE configuracao.language_program_certification
    ADD CONSTRAINT chk_language_program_certification
        CHECK (
            certification IN (
                'TOEFL',
                'IELTS',
                'CAMBRIDGE',
                'TOEIC',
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
        );
