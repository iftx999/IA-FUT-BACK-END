-- T024: dossiê do adversário, versionado. Ver docs/04-ia-adversario.md.
-- Cada geração é uma linha nova (versão seguinte da partida); nada é alterado nem apagado.
CREATE TABLE dossie_adversario (
    id            UUID PRIMARY KEY,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    partida_id    UUID        NOT NULL REFERENCES partida (id),
    adversario_id UUID        NOT NULL REFERENCES time_futebol (id),
    versao        INTEGER     NOT NULL CHECK (versao >= 1),
    formato       INTEGER     NOT NULL CHECK (formato >= 1),
    conteudo      JSONB       NOT NULL,
    gerado_em     TIMESTAMPTZ NOT NULL,
    gerado_por    UUID        REFERENCES usuario (id),
    CONSTRAINT uq_dossie_versao UNIQUE (clube_id, partida_id, versao)
);
CREATE INDEX ix_dossie_adversario_clube ON dossie_adversario (clube_id);
SELECT habilitar_isolamento_por_clube('dossie_adversario');
