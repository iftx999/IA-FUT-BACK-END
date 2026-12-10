-- T019: painel de saúde das fontes.

-- Reexecução manual de uma coleta: nova linha que aponta para a original (o histórico e o conteúdo
-- bruto da original ficam intactos). A janela agendada continua rodando uma vez só.
ALTER TABLE coleta_bruta ADD COLUMN reexecucao_de UUID REFERENCES coleta_bruta (id);
ALTER TABLE coleta_bruta ADD COLUMN tamanho_bytes INTEGER;
UPDATE coleta_bruta SET tamanho_bytes = octet_length(conteudo) WHERE conteudo IS NOT NULL;
ALTER TABLE coleta_bruta DROP CONSTRAINT uq_coleta_janela;
CREATE UNIQUE INDEX uq_coleta_janela ON coleta_bruta (fonte_id, partida_id, antecedencia_min)
    WHERE reexecucao_de IS NULL;
CREATE INDEX ix_coleta_bruta_fonte ON coleta_bruta (fonte_id, iniciada_em DESC);

-- Conflito entre fontes (ou entre uma fonte e a tabela oficial) à espera do analista. Chega pela fila
-- coleta.conflito; a mesma divergência pendente (partida, dado e valores) não entra duas vezes.
CREATE TABLE conflito_em_revisao (
    id            UUID         PRIMARY KEY,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    evento_id     UUID         NOT NULL,
    partida_id    UUID         NOT NULL,
    partida       VARCHAR(200),
    dado          VARCHAR(120) NOT NULL,
    -- [{"fonte": "...", "valor": "..."}], na ordem do evento.
    valores       JSONB        NOT NULL,
    chave         VARCHAR(64)  NOT NULL,
    situacao      VARCHAR(10)  NOT NULL CHECK (situacao IN ('PENDENTE', 'RESOLVIDO')),
    ocorrido_em   TIMESTAMPTZ  NOT NULL,
    -- Fonte cujo valor o analista confirmou como correto.
    valor_escolhido VARCHAR(200),
    resolvido_em  TIMESTAMPTZ,
    resolvido_por UUID REFERENCES usuario (id),
    CONSTRAINT uq_conflito_evento UNIQUE (evento_id),
    CONSTRAINT ck_conflito_resolvido CHECK (situacao = 'PENDENTE' OR resolvido_em IS NOT NULL)
);
CREATE INDEX ix_conflito_em_revisao_clube ON conflito_em_revisao (clube_id, ocorrido_em);
CREATE UNIQUE INDEX uq_conflito_pendente ON conflito_em_revisao (clube_id, chave) WHERE situacao = 'PENDENTE';
SELECT habilitar_isolamento_por_clube('conflito_em_revisao');

-- Histórico das ações do analista e do gestor sobre a coleta (quem fez o quê e quando).
CREATE TABLE acao_na_coleta (
    id         UUID         PRIMARY KEY,
    clube_id   UUID         NOT NULL REFERENCES clube (id),
    usuario_id UUID         NOT NULL REFERENCES usuario (id),
    tipo       VARCHAR(25)  NOT NULL CHECK (tipo IN ('REEXECUTAR_COLETA', 'PAUSAR_FONTE', 'ATIVAR_FONTE',
                                                     'LIGAR_NOME', 'IGNORAR_NOME', 'RESOLVER_CONFLITO')),
    -- Item afetado (coleta, fonte, equivalência ou conflito) e uma frase para o histórico.
    alvo_id    UUID         NOT NULL,
    descricao  VARCHAR(300) NOT NULL,
    feita_em   TIMESTAMPTZ  NOT NULL
);
CREATE INDEX ix_acao_na_coleta_clube ON acao_na_coleta (clube_id, feita_em DESC);
SELECT habilitar_isolamento_por_clube('acao_na_coleta');
