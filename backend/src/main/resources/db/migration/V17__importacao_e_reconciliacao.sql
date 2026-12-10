-- T013: importação dos dados das fontes e reconciliação de nomes (docs/03-coleta-e-verificacao.md).

-- Liga o identificador da fonte (id externo e nome) a uma entidade do sistema. Única por fonte, tipo e
-- id externo: reimportar nunca duplica. Competição, time e atleta sem candidato seguro ficam PENDENTE
-- (fila de revisão do analista); partida e cartão são ligados pela própria importação.
CREATE TABLE equivalencia_externa (
    id            UUID PRIMARY KEY,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    fonte_id      UUID         NOT NULL,
    tipo          VARCHAR(12)  NOT NULL CHECK (tipo IN ('COMPETICAO', 'TIME', 'ATLETA', 'PARTIDA', 'CARTAO')),
    id_externo    VARCHAR(120) NOT NULL,
    nome_na_fonte VARCHAR(200),
    entidade_id   UUID,
    situacao      VARCHAR(10)  NOT NULL CHECK (situacao IN ('LIGADA', 'PENDENTE', 'IGNORADA')),
    -- Sugestões para o analista (ids separados por vírgula, do mais parecido).
    candidatos    VARCHAR(400),
    automatica    BOOLEAN      NOT NULL,
    criada_em     TIMESTAMPTZ  NOT NULL,
    resolvida_em  TIMESTAMPTZ,
    resolvida_por UUID REFERENCES usuario (id),
    CONSTRAINT fk_equivalencia_fonte FOREIGN KEY (fonte_id, clube_id) REFERENCES fonte_dados (id, clube_id),
    CONSTRAINT uq_equivalencia_chave UNIQUE (fonte_id, tipo, id_externo),
    CONSTRAINT ck_equivalencia_ligada CHECK (situacao <> 'LIGADA' OR entidade_id IS NOT NULL)
);
CREATE INDEX ix_equivalencia_externa_clube ON equivalencia_externa (clube_id);
CREATE INDEX ix_equivalencia_externa_pendente ON equivalencia_externa (clube_id, criada_em)
    WHERE situacao = 'PENDENTE';
SELECT habilitar_isolamento_por_clube('equivalencia_externa');

-- Resultado da importação de cada coleta (a reimportação substitui).
CREATE TABLE importacao_coleta (
    coleta_id           UUID PRIMARY KEY REFERENCES coleta_bruta (id),
    clube_id            UUID         NOT NULL REFERENCES clube (id),
    fonte_id            UUID         NOT NULL,
    situacao            VARCHAR(15)  NOT NULL CHECK (situacao IN ('COMPLETA', 'COM_PENDENCIAS', 'INVALIDA')),
    partidas_importadas INTEGER      NOT NULL,
    partidas_pendentes  INTEGER      NOT NULL,
    cartoes_importados  INTEGER      NOT NULL,
    cartoes_pendentes   INTEGER      NOT NULL,
    cartoes_recusados   INTEGER      NOT NULL,
    erro                VARCHAR(300),
    processada_em       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_importacao_fonte FOREIGN KEY (fonte_id, clube_id) REFERENCES fonte_dados (id, clube_id)
);
CREATE INDEX ix_importacao_coleta_clube ON importacao_coleta (clube_id, processada_em DESC);
SELECT habilitar_isolamento_por_clube('importacao_coleta');
