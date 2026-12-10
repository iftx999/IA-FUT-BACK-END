-- T009: escalação do clube por partida (formação, titulares por vaga e reservas na ordem do banco).

CREATE TABLE escalacao (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    partida_id    UUID        NOT NULL,
    formacao      VARCHAR(20) NOT NULL,
    atualizada_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_escalacao_id_clube UNIQUE (id, clube_id),
    CONSTRAINT uq_escalacao_partida UNIQUE (clube_id, partida_id),
    CONSTRAINT fk_escalacao_partida FOREIGN KEY (partida_id) REFERENCES partida (id)
);
CREATE INDEX ix_escalacao_clube ON escalacao (clube_id);
SELECT habilitar_isolamento_por_clube('escalacao');

CREATE TABLE escalacao_atleta (
    escalacao_id UUID       NOT NULL,
    clube_id     UUID       NOT NULL REFERENCES clube (id),
    atleta_id    UUID       NOT NULL,
    titular      BOOLEAN    NOT NULL,
    -- Titular: índice da vaga na formação (0 a 10). Reserva: posição no banco.
    ordem        SMALLINT   NOT NULL CHECK (ordem >= 0),
    PRIMARY KEY (escalacao_id, atleta_id),
    CONSTRAINT uq_escalacao_atleta_ordem UNIQUE (escalacao_id, titular, ordem),
    CONSTRAINT fk_escalacao_atleta_escalacao FOREIGN KEY (escalacao_id, clube_id)
        REFERENCES escalacao (id, clube_id) ON DELETE CASCADE,
    CONSTRAINT fk_escalacao_atleta_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT ck_escalacao_atleta_vaga CHECK (NOT titular OR ordem < 11)
);
CREATE INDEX ix_escalacao_atleta_clube ON escalacao_atleta (clube_id);
CREATE INDEX ix_escalacao_atleta_atleta ON escalacao_atleta (atleta_id);
SELECT habilitar_isolamento_por_clube('escalacao_atleta');
