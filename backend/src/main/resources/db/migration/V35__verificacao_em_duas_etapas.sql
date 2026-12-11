-- T041: verificação em duas etapas (código temporário, RFC 6238). Ver docs/adr/0019-verificacao-em-duas-etapas.md.
-- Tabelas globais, como token_de_senha: são lidas no login, antes de haver clube no contexto.

-- Segredo cifrado pela aplicação (SEGUNDO_FATOR_CHAVE). Sem ativado_em, a pessoa começou e não confirmou.
CREATE TABLE segundo_fator (
    usuario_id   UUID PRIMARY KEY REFERENCES usuario (id),
    segredo      BYTEA       NOT NULL,
    criado_em    TIMESTAMPTZ NOT NULL,
    ativado_em   TIMESTAMPTZ,
    -- Intervalo de 30 s do último código aceito: o mesmo código não entra duas vezes.
    ultimo_passo BIGINT      NOT NULL DEFAULT 0
);

-- Só o resumo com chave (HMAC) do código.
CREATE TABLE codigo_de_recuperacao (
    id         UUID PRIMARY KEY,
    usuario_id UUID        NOT NULL REFERENCES segundo_fator (usuario_id) ON DELETE CASCADE,
    resumo     VARCHAR(64) NOT NULL,
    usado_em   TIMESTAMPTZ,
    CONSTRAINT uq_codigo_de_recuperacao UNIQUE (usuario_id, resumo)
);

ALTER TABLE tentativa_de_acesso DROP CONSTRAINT tentativa_de_acesso_tipo_check;
ALTER TABLE tentativa_de_acesso ADD CONSTRAINT ck_tentativa_de_acesso_tipo
    CHECK (tipo IN ('SENHA', 'RECUPERACAO', 'CONVITE', 'CODIGO'));
