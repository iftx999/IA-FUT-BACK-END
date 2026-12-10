-- T030: cruzamento com o seu elenco. Ver docs/04-ia-adversario.md.

-- Sugestão do cruzamento que a comissão descartou. A linha nunca se apaga: desfazer o descarte só marca
-- quando e por quem, e o histórico serve para melhorar a ferramenta. "chave" é o resumo dos itens
-- calculados que sustentam a sugestão: o descarte vale nas versões seguintes do relatório da partida
-- enquanto os dados forem os mesmos. Motivo em lista fechada, sem texto livre (nada de dado clínico aqui).
CREATE TABLE sugestao_descartada (
    id             UUID PRIMARY KEY,
    clube_id       UUID        NOT NULL REFERENCES clube (id),
    partida_id     UUID        NOT NULL REFERENCES partida (id),
    relatorio_id   UUID        NOT NULL REFERENCES relatorio_adversario (id),
    afirmacao      INTEGER     NOT NULL CHECK (afirmacao >= 0),
    chave          CHAR(64)    NOT NULL,
    motivo         VARCHAR(30) NOT NULL CHECK (motivo IN
        ('NAO_SE_APLICA', 'DADO_ERRADO', 'JA_CONSIDERADA', 'POUCO_RELEVANTE', 'OUTRO')),
    descartada_por UUID        NOT NULL REFERENCES usuario (id),
    descartada_em  TIMESTAMPTZ NOT NULL,
    restaurada_por UUID REFERENCES usuario (id),
    restaurada_em  TIMESTAMPTZ,
    CHECK ((restaurada_por IS NULL) = (restaurada_em IS NULL))
);
CREATE INDEX ix_sugestao_descartada_clube ON sugestao_descartada (clube_id);
CREATE UNIQUE INDEX uq_sugestao_descartada_ativa ON sugestao_descartada (clube_id, partida_id, chave)
    WHERE restaurada_em IS NULL;
SELECT habilitar_isolamento_por_clube('sugestao_descartada');

-- Formação que os oponentes usaram nos jogos do clube: fatos por partida.
CREATE INDEX ix_fato_verificado_partida ON fato_verificado (clube_id, partida_id) WHERE partida_id IS NOT NULL;
