-- T015: importação de resultados e conferência da tabela com a classificação oficial.

-- Coleta depois do início do jogo (antecedência negativa), para buscar o resultado.
ALTER TABLE coleta_bruta DROP CONSTRAINT coleta_bruta_antecedencia_min_check;
ALTER TABLE coleta_bruta ADD CONSTRAINT coleta_bruta_antecedencia_min_check CHECK (antecedencia_min <> 0);

-- Situação e placar lançados à mão e ainda não conferidos por uma fonte. Resultado de antes da T015
-- não tem como ser distinguido: fica como não manual.
ALTER TABLE partida ADD COLUMN resultado_manual BOOLEAN NOT NULL DEFAULT false;

-- Diferença entre a tabela calculada e a classificação oficial trazida por uma fonte. Uma aberta por
-- competição e fonte; a próxima conferência igual não gera outra, uma diferente substitui a anterior e
-- uma sem diferença a encerra.
CREATE TABLE divergencia_tabela (
    id            UUID         PRIMARY KEY,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    competicao_id UUID         NOT NULL,
    fonte_id      UUID         NOT NULL,
    -- Nome da fonte na hora da conferência (o calendário não depende do catálogo de fontes).
    fonte         VARCHAR(120) NOT NULL,
    coleta_id     UUID         NOT NULL,
    chave         VARCHAR(64)  NOT NULL,
    -- [{"timeId": "...", "time": "...", "posicaoCalculada": 3, "pontosCalculados": 40, ...}]
    diferencas    JSONB        NOT NULL,
    situacao      VARCHAR(10)  NOT NULL CHECK (situacao IN ('ABERTA', 'SUPERADA')),
    detectada_em  TIMESTAMPTZ  NOT NULL,
    superada_em   TIMESTAMPTZ,
    CONSTRAINT fk_divergencia_competicao FOREIGN KEY (competicao_id, clube_id) REFERENCES competicao (id, clube_id),
    CONSTRAINT ck_divergencia_superada CHECK (situacao = 'ABERTA' OR superada_em IS NOT NULL)
);
CREATE INDEX ix_divergencia_tabela_clube ON divergencia_tabela (clube_id, detectada_em);
CREATE UNIQUE INDEX uq_divergencia_aberta ON divergencia_tabela (clube_id, competicao_id, fonte_id)
    WHERE situacao = 'ABERTA';
SELECT habilitar_isolamento_por_clube('divergencia_tabela');
