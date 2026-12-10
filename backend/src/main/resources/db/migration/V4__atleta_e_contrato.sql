-- T005: elenco (atletas) e contratos. Ambos isolados por clube (ADR 0003).

CREATE TABLE atleta (
    id              UUID PRIMARY KEY,
    clube_id        UUID         NOT NULL REFERENCES clube (id),
    nome            VARCHAR(120) NOT NULL,
    -- Nome em minúsculas e sem acentos, para a busca (calculado pela aplicação).
    nome_busca      VARCHAR(120) NOT NULL,
    posicao         VARCHAR(30)  NOT NULL CHECK (posicao IN (
        'GOLEIRO', 'LATERAL_DIREITO', 'LATERAL_ESQUERDO', 'ZAGUEIRO', 'VOLANTE',
        'MEIO_CAMPO', 'MEIA_ATACANTE', 'PONTA_ESQUERDA', 'PONTA_DIREITA', 'CENTROAVANTE')),
    data_nascimento DATE         NOT NULL,
    -- Exclusão lógica: atleta com histórico nunca é apagado.
    ativo           BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Permite que tabelas filhas garantam, por FK, que o atleta é do mesmo clube.
    CONSTRAINT uq_atleta_id_clube UNIQUE (id, clube_id)
);
CREATE INDEX ix_atleta_clube_ativo ON atleta (clube_id, ativo, nome_busca);
SELECT habilitar_isolamento_por_clube('atleta');

-- Contrato vigente do atleta (um por atleta). Visível apenas ao GESTOR.
CREATE TABLE contrato (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    atleta_id     UUID        NOT NULL,
    inicio        DATE        NOT NULL,
    fim           DATE        NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_contrato_atleta UNIQUE (atleta_id),
    CONSTRAINT fk_contrato_atleta_mesmo_clube FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT ck_contrato_periodo CHECK (fim >= inicio)
);
CREATE INDEX ix_contrato_clube ON contrato (clube_id);
SELECT habilitar_isolamento_por_clube('contrato');
