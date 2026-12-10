-- T012: catálogo de fontes por clube, coletas brutas e memória de eventos processados.

CREATE TABLE fonte_dados (
    id                UUID          PRIMARY KEY,
    clube_id          UUID          NOT NULL REFERENCES clube (id),
    nome              VARCHAR(120)  NOT NULL,
    tipo              VARCHAR(30)   NOT NULL CHECK (tipo IN ('OFICIAL', 'API_ESPORTIVA', 'ESTATISTICA_ABERTA',
                                                             'IMPRENSA', 'DEFINIDA_PELO_CLUBE')),
    url               VARCHAR(500),
    -- Implementação de ConectorDeFonte que busca o dado.
    conector          VARCHAR(60)   NOT NULL,
    peso_confianca    NUMERIC(3, 2) NOT NULL CHECK (peso_confianca BETWEEN 0 AND 1),
    modo_uso          VARCHAR(30)   NOT NULL CHECK (modo_uso IN ('SO_ALERTAR', 'ALIMENTA_RELATORIO')),
    ativa             BOOLEAN       NOT NULL DEFAULT TRUE,
    -- Horários de coleta em minutos antes do jogo (ex.: {2880,1440,120} = 48 h, 24 h e 2 h).
    antecedencias_min INTEGER[]     NOT NULL,
    criado_em         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    atualizado_em     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_fonte_dados_nome UNIQUE (clube_id, nome),
    CONSTRAINT uq_fonte_dados_id_clube UNIQUE (id, clube_id)
);
CREATE INDEX ix_fonte_dados_clube ON fonte_dados (clube_id);
SELECT habilitar_isolamento_por_clube('fonte_dados');

CREATE TABLE coleta_bruta (
    id                  UUID         PRIMARY KEY,
    clube_id            UUID         NOT NULL REFERENCES clube (id),
    fonte_id            UUID         NOT NULL,
    partida_id          UUID         NOT NULL,
    antecedencia_min    INTEGER      NOT NULL CHECK (antecedencia_min > 0),
    status              VARCHAR(20)  NOT NULL CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA', 'FALHOU')),
    tentativas          INTEGER      NOT NULL DEFAULT 0,
    iniciada_em         TIMESTAMPTZ  NOT NULL,
    concluida_em        TIMESTAMPTZ,
    -- Dado bruto como veio da fonte: sempre guardado, antes de qualquer leitura.
    conteudo            BYTEA,
    tipo_conteudo       VARCHAR(120),
    url_origem          VARCHAR(1000),
    hash_sha256         CHAR(64),
    erro                VARCHAR(300),
    -- Saída do evento (ColetaConcluida/ColetaFalhou) confirmada; nulo = republicar.
    evento_publicado_em TIMESTAMPTZ,
    CONSTRAINT fk_coleta_fonte FOREIGN KEY (fonte_id, clube_id) REFERENCES fonte_dados (id, clube_id),
    CONSTRAINT fk_coleta_partida FOREIGN KEY (partida_id) REFERENCES partida (id),
    -- Cada janela (fonte, partida, antecedência) roda uma vez só, mesmo com várias instâncias.
    CONSTRAINT uq_coleta_janela UNIQUE (fonte_id, partida_id, antecedencia_min),
    CONSTRAINT ck_coleta_concluida_com_conteudo CHECK (status <> 'CONCLUIDA' OR conteudo IS NOT NULL)
);
CREATE INDEX ix_coleta_bruta_clube ON coleta_bruta (clube_id, iniciada_em DESC);
CREATE INDEX ix_coleta_bruta_partida ON coleta_bruta (partida_id);
CREATE INDEX ix_coleta_bruta_evento_pendente ON coleta_bruta (clube_id)
    WHERE evento_publicado_em IS NULL AND status <> 'EM_ANDAMENTO';
SELECT habilitar_isolamento_por_clube('coleta_bruta');

-- Consumidores idempotentes: um registro por (consumidor, evento).
CREATE TABLE evento_processado (
    consumidor    VARCHAR(80) NOT NULL,
    evento_id     UUID        NOT NULL,
    clube_id      UUID        NOT NULL REFERENCES clube (id),
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumidor, evento_id)
);
CREATE INDEX ix_evento_processado_clube ON evento_processado (clube_id);
SELECT habilitar_isolamento_por_clube('evento_processado');

-- Agendador: quais clubes têm fonte ativa (passa por cima da RLS, só devolve ids).
CREATE FUNCTION ingestao_clubes_com_fontes_ativas()
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM fonte_dados WHERE ativa
$$;
REVOKE ALL ON FUNCTION ingestao_clubes_com_fontes_ativas() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION ingestao_clubes_com_fontes_ativas() TO ${app_role};
