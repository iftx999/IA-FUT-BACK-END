-- T016: carga de treino por sessão e minutos jogados (duração da partida e substituições).

CREATE TABLE carga_treino (
    id            UUID          PRIMARY KEY,
    clube_id      UUID          NOT NULL REFERENCES clube (id),
    atleta_id     UUID          NOT NULL,
    data          DATE          NOT NULL,
    -- Sessão do dia (1 = primeira). Reimportar a mesma (atleta, data, sessão) substitui a anterior.
    sessao        SMALLINT      NOT NULL DEFAULT 1 CHECK (sessao BETWEEN 1 AND 3),
    minutos       INTEGER       NOT NULL CHECK (minutos BETWEEN 1 AND 600),
    -- Valor definido pela preparação física (ex.: PSE × minutos). Sem unidade fixa.
    carga         NUMERIC(8, 2) NOT NULL CHECK (carga >= 0),
    -- Esforço percebido, escala de 0 a 10. Opcional.
    pse           SMALLINT      CHECK (pse BETWEEN 0 AND 10),
    origem        VARCHAR(10)   NOT NULL CHECK (origem IN ('MANUAL', 'CSV')),
    criado_em     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_carga_treino_sessao UNIQUE (clube_id, atleta_id, data, sessao),
    CONSTRAINT fk_carga_treino_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_carga_treino_clube_data ON carga_treino (clube_id, data);
CREATE INDEX ix_carga_treino_atleta_data ON carga_treino (atleta_id, data);
SELECT habilitar_isolamento_por_clube('carga_treino');

-- Duração jogada (com acréscimos e prorrogação). Sem registro vale gf.carga.duracao-padrao-min.
CREATE TABLE minutagem_partida (
    partida_id    UUID        PRIMARY KEY REFERENCES partida (id),
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    duracao_min   INTEGER     NOT NULL CHECK (duracao_min BETWEEN 1 AND 150),
    atualizada_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_minutagem_partida_clube ON minutagem_partida (clube_id);
SELECT habilitar_isolamento_por_clube('minutagem_partida');

CREATE TABLE substituicao (
    id             UUID        PRIMARY KEY,
    clube_id       UUID        NOT NULL REFERENCES clube (id),
    partida_id     UUID        NOT NULL REFERENCES partida (id),
    minuto         INTEGER     NOT NULL CHECK (minuto BETWEEN 0 AND 150),
    sai_atleta_id  UUID        NOT NULL,
    entra_atleta_id UUID       NOT NULL,
    CONSTRAINT fk_substituicao_sai FOREIGN KEY (sai_atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT fk_substituicao_entra FOREIGN KEY (entra_atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT ck_substituicao_atletas CHECK (sai_atleta_id <> entra_atleta_id),
    CONSTRAINT uq_substituicao_entra UNIQUE (partida_id, entra_atleta_id)
);
CREATE INDEX ix_substituicao_clube ON substituicao (clube_id);
CREATE INDEX ix_substituicao_partida ON substituicao (partida_id);
SELECT habilitar_isolamento_por_clube('substituicao');
