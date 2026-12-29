-- Correção da redação em segundo plano: a tentativa é gravada antes da resposta da IA.

ALTER TABLE academico.essay_correction
    ADD COLUMN ai_status VARCHAR(20),
    ADD COLUMN created_at TIMESTAMP(6) WITHOUT TIME ZONE,
    -- Último pedido à IA (envio ou nova tentativa); é a data que conta na cota do mês.
    ADD COLUMN ai_requested_at TIMESTAMP(6) WITHOUT TIME ZONE,
    -- O aluno marcou "Pedir correção de um professor" no envio. O pedido só vira
    -- review_status = REQUESTED quando a IA termina, ou quando o aluno confirma após uma falha.
    ADD COLUMN request_teacher_review BOOLEAN NOT NULL DEFAULT FALSE;

-- Tentativas gravadas antes desta versão já tinham o resultado da IA.
UPDATE academico.essay_correction
SET ai_status = 'COMPLETED',
    created_at = corrected_at,
    ai_requested_at = corrected_at,
    request_teacher_review = review_status <> 'NOT_REQUESTED';

ALTER TABLE academico.essay_correction
    ALTER COLUMN ai_status SET NOT NULL,
    ALTER COLUMN created_at SET NOT NULL,
    ALTER COLUMN ai_requested_at SET NOT NULL,
    ALTER COLUMN ai_score DROP NOT NULL,
    ALTER COLUMN score DROP NOT NULL,
    ALTER COLUMN criteria DROP NOT NULL,
    ALTER COLUMN errors DROP NOT NULL,
    ALTER COLUMN revision_suggestions DROP NOT NULL,
    ALTER COLUMN general_feedback DROP NOT NULL,
    ALTER COLUMN corrected_at DROP NOT NULL,
    ADD CONSTRAINT chk_essay_correction_ai_status
        CHECK (ai_status IN ('PENDING', 'COMPLETED', 'FAILED'));

-- A cota passa a contar por ai_requested_at, ignorando as falhas.
DROP INDEX academico.idx_essay_correction_student_corrected_at;

CREATE INDEX idx_essay_correction_student_ai_requested_at
    ON academico.essay_correction (student_id, ai_requested_at);

-- Notificação de aluno sem instituição (ex.: resultado da correção da redação).
ALTER TABLE evento.notification
    ALTER COLUMN company_id DROP NOT NULL,
    -- Id do que gerou a notificação (ex.: a tentativa de redação), para o front abrir o item.
    ADD COLUMN reference_id UUID;
