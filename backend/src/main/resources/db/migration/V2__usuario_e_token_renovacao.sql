-- T002: usuários e tokens de renovação.
-- O vínculo com o clube (clube_id) e a RLS entram na T003.
CREATE TABLE usuario (
    id            UUID PRIMARY KEY,
    nome          VARCHAR(120) NOT NULL,
    email         VARCHAR(254) NOT NULL,
    senha_hash    VARCHAR(100) NOT NULL,
    perfil        VARCHAR(30)  NOT NULL
        CHECK (perfil IN ('GESTOR', 'COMISSAO_TECNICA', 'PREPARACAO_FISICA', 'MEDICO', 'ANALISTA')),
    ativo         BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_usuario_email UNIQUE (email),
    CONSTRAINT ck_usuario_email_minusculo CHECK (email = lower(email))
);

-- Guarda só o hash SHA-256 do token; o valor bruto existe apenas no cookie do navegador.
CREATE TABLE token_renovacao (
    id          UUID PRIMARY KEY,
    usuario_id  UUID        NOT NULL REFERENCES usuario (id),
    hash        VARCHAR(64) NOT NULL,
    expira_em   TIMESTAMPTZ NOT NULL,
    revogado_em TIMESTAMPTZ,
    criado_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_token_renovacao_hash UNIQUE (hash)
);

CREATE INDEX ix_token_renovacao_usuario ON token_renovacao (usuario_id) WHERE revogado_em IS NULL;
