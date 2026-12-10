-- T011: regras da tabela por competição (critérios de desempate e zonas coloridas).
-- A classificação em si é derivada das partidas e não é gravada.

CREATE TABLE regra_classificacao (
    competicao_id UUID         NOT NULL,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    -- Ordem dos critérios de desempate depois dos pontos, separados por vírgula.
    criterios     VARCHAR(300) NOT NULL,
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (competicao_id),
    CONSTRAINT fk_regra_classificacao_competicao FOREIGN KEY (competicao_id) REFERENCES competicao (id)
);
CREATE INDEX ix_regra_classificacao_clube ON regra_classificacao (clube_id);
SELECT habilitar_isolamento_por_clube('regra_classificacao');

CREATE TABLE zona_classificacao (
    competicao_id UUID        NOT NULL REFERENCES regra_classificacao (competicao_id) ON DELETE CASCADE,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    inicio        SMALLINT    NOT NULL CHECK (inicio >= 1),
    fim           SMALLINT    NOT NULL,
    nome          VARCHAR(40) NOT NULL,
    cor           VARCHAR(20) NOT NULL,
    PRIMARY KEY (competicao_id, inicio),
    CONSTRAINT ck_zona_classificacao_faixa CHECK (fim >= inicio)
);
CREATE INDEX ix_zona_classificacao_clube ON zona_classificacao (clube_id);
SELECT habilitar_isolamento_por_clube('zona_classificacao');
