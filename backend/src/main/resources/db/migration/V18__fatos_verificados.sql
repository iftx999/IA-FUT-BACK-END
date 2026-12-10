-- T014: fatos verificados e rastreabilidade (docs/03-coleta-e-verificacao.md).

-- Cada dado externo que entra no sistema vira um fato com origem, data e confiança. Um fato por fonte,
-- tipo e chave externa (id do item na fonte): reimportar atualiza, nunca duplica. A verificação cruzada
-- (fase 3) junta fatos de fontes diferentes; aqui cada fato tem uma fonte.
CREATE TABLE fato_verificado (
    id             UUID          PRIMARY KEY,
    clube_id       UUID          NOT NULL REFERENCES clube (id),
    tipo           VARCHAR(20)   NOT NULL CHECK (tipo IN ('RESULTADO', 'CARTAO', 'SUSPENSAO', 'LESAO_INFORMADA')),
    chave_externa  VARCHAR(120)  NOT NULL,
    -- Valor estruturado, como a fonte informou (nomes de times já reconciliados).
    valor          JSONB         NOT NULL,
    descricao      VARCHAR(300)  NOT NULL,
    confianca      VARCHAR(25)   NOT NULL CHECK (confianca IN ('OFICIAL', 'CONFIRMADO_POR_VARIAS', 'RUMOR')),
    fonte_id       UUID          NOT NULL,
    -- Coleta mais recente que trouxe o fato (o histórico completo fica em fato_coleta).
    coleta_id      UUID          NOT NULL REFERENCES coleta_bruta (id),
    -- URL pública da fonte, sem query string nem credenciais.
    url            VARCHAR(500),
    coletado_em    TIMESTAMPTZ   NOT NULL,
    partida_id     UUID          REFERENCES partida (id),
    -- Item do sistema que o fato alimentou (partida ou cartão), quando houver.
    entidade_id    UUID,
    times          UUID[]        NOT NULL DEFAULT '{}',
    registrado_em  TIMESTAMPTZ   NOT NULL,
    atualizado_em  TIMESTAMPTZ   NOT NULL,
    CONSTRAINT fk_fato_fonte FOREIGN KEY (fonte_id, clube_id) REFERENCES fonte_dados (id, clube_id),
    CONSTRAINT uq_fato_chave UNIQUE (fonte_id, tipo, chave_externa)
);
CREATE INDEX ix_fato_verificado_clube ON fato_verificado (clube_id, coletado_em DESC);
CREATE INDEX ix_fato_verificado_times ON fato_verificado USING GIN (times);
CREATE INDEX ix_fato_verificado_entidade ON fato_verificado (entidade_id) WHERE entidade_id IS NOT NULL;
CREATE INDEX ix_fato_verificado_coleta ON fato_verificado (coleta_id);
SELECT habilitar_isolamento_por_clube('fato_verificado');

-- Toda coleta que trouxe o fato: do fato se chega à ColetaBruta, e da coleta aos fatos que dela saíram.
CREATE TABLE fato_coleta (
    fato_id   UUID NOT NULL REFERENCES fato_verificado (id),
    coleta_id UUID NOT NULL REFERENCES coleta_bruta (id),
    clube_id  UUID NOT NULL REFERENCES clube (id),
    PRIMARY KEY (fato_id, coleta_id)
);
CREATE INDEX ix_fato_coleta_clube ON fato_coleta (clube_id);
CREATE INDEX ix_fato_coleta_coleta ON fato_coleta (coleta_id);
SELECT habilitar_isolamento_por_clube('fato_coleta');
