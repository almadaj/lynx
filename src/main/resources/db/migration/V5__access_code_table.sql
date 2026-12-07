CREATE TABLE organizacao.access_code (
    id UUID PRIMARY KEY,
    code VARCHAR(8) NOT NULL,
    role VARCHAR(20) NOT NULL,
    company_id UUID NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uk_access_code_code
        UNIQUE (code),

    CONSTRAINT ck_access_code_role
        CHECK (role IN ('STUDENT', 'TEACHER')),

    CONSTRAINT fk_access_code_company
        FOREIGN KEY (company_id)
        REFERENCES organizacao.company(id)
);