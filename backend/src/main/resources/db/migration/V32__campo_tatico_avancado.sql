-- T034: versões A e B por partida, posição livre dos titulares e setas de movimentação.

ALTER TABLE escalacao
    ADD COLUMN versao    VARCHAR(20) NOT NULL DEFAULT 'A' CHECK (versao IN ('A', 'B')),
    -- A versão usada no jogo: só ela conta nos minutos jogados e no relatório do adversário.
    ADD COLUMN principal BOOLEAN    NOT NULL DEFAULT TRUE;
ALTER TABLE escalacao
    ALTER COLUMN versao DROP DEFAULT,
    ALTER COLUMN principal DROP DEFAULT;
ALTER TABLE escalacao DROP CONSTRAINT uq_escalacao_partida;
ALTER TABLE escalacao ADD CONSTRAINT uq_escalacao_partida_versao UNIQUE (clube_id, partida_id, versao);
CREATE UNIQUE INDEX uq_escalacao_principal ON escalacao (clube_id, partida_id) WHERE principal;

-- Posição livre, em % do campo. Nula: o atleta fica no lugar da vaga na formação.
ALTER TABLE escalacao_atleta
    ADD COLUMN x NUMERIC(5, 2) CHECK (x BETWEEN 0 AND 100),
    ADD COLUMN y NUMERIC(5, 2) CHECK (y BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_escalacao_atleta_posicao CHECK ((x IS NULL) = (y IS NULL) AND (titular OR x IS NULL));

CREATE TABLE escalacao_seta (
    escalacao_id UUID          NOT NULL,
    clube_id     UUID          NOT NULL REFERENCES clube (id),
    ordem        SMALLINT      NOT NULL CHECK (ordem >= 0),
    -- A seta sai de onde o atleta está; só o destino é gravado.
    atleta_id    UUID          NOT NULL,
    funcao       VARCHAR(20)   NOT NULL CHECK (funcao IN ('DESLOCAMENTO', 'APOIO', 'MARCACAO')),
    x            NUMERIC(5, 2) NOT NULL CHECK (x BETWEEN 0 AND 100),
    y            NUMERIC(5, 2) NOT NULL CHECK (y BETWEEN 0 AND 100),
    PRIMARY KEY (escalacao_id, ordem),
    CONSTRAINT fk_escalacao_seta_escalacao FOREIGN KEY (escalacao_id, clube_id)
        REFERENCES escalacao (id, clube_id) ON DELETE CASCADE,
    CONSTRAINT fk_escalacao_seta_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_escalacao_seta_clube ON escalacao_seta (clube_id);
CREATE INDEX ix_escalacao_seta_atleta ON escalacao_seta (atleta_id);
SELECT habilitar_isolamento_por_clube('escalacao_seta');
