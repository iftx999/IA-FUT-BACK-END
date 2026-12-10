-- T025: relatório do adversário redigido pelo LLM sobre o dossiê (T024), validado e versionado.
-- Cada geração é uma linha nova (versão seguinte da partida); nada é alterado nem apagado.
CREATE TABLE relatorio_adversario (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    partida_id    UUID        NOT NULL REFERENCES partida (id),
    dossie_id     UUID        NOT NULL REFERENCES dossie_adversario (id),
    versao        INTEGER     NOT NULL CHECK (versao >= 1),
    formato       INTEGER     NOT NULL CHECK (formato >= 1),
    conteudo      JSONB       NOT NULL,
    -- Fatos verificados por trás das afirmações, para achar os relatórios afetados quando um fato muda.
    fatos_citados UUID[]      NOT NULL,
    modelo        VARCHAR(80),
    versao_prompt VARCHAR(80),
    gerado_em     TIMESTAMPTZ NOT NULL,
    gerado_por    UUID        REFERENCES usuario (id),
    CONSTRAINT uq_relatorio_versao UNIQUE (clube_id, partida_id, versao)
);
CREATE INDEX ix_relatorio_adversario_clube ON relatorio_adversario (clube_id);
CREATE INDEX ix_relatorio_adversario_dossie ON relatorio_adversario (dossie_id);
CREATE INDEX ix_relatorio_adversario_fatos ON relatorio_adversario USING GIN (fatos_citados);
SELECT habilitar_isolamento_por_clube('relatorio_adversario');
