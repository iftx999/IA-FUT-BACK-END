-- T022: fatos extraídos de texto (RSS) pelo serviço de IA. Ver docs/03-coleta-e-verificacao.md.

ALTER TABLE fato_verificado DROP CONSTRAINT fato_verificado_tipo_check;
ALTER TABLE fato_verificado ADD CONSTRAINT fato_verificado_tipo_check CHECK (tipo IN
    ('RESULTADO', 'CARTAO', 'SUSPENSAO', 'LESAO_INFORMADA', 'RETORNO', 'PROVAVEL_ESCALACAO', 'MUDANCA_TATICA'));

-- Cada item de feed vira um texto a extrair (uma vez por fonte: a chave é o guid ou o link). O texto fica
-- só até a extração; depois sobram título, URL e o resultado. Nunca é republicado.
CREATE TABLE texto_coletado (
    id             UUID PRIMARY KEY,
    clube_id       UUID          NOT NULL REFERENCES clube (id),
    fonte_id       UUID          NOT NULL,
    coleta_id      UUID          NOT NULL REFERENCES coleta_bruta (id),
    chave          VARCHAR(64)   NOT NULL,
    url            VARCHAR(500),
    titulo         VARCHAR(300)  NOT NULL,
    texto          TEXT,
    publicado_em   TIMESTAMPTZ,
    situacao       VARCHAR(10)   NOT NULL CHECK (situacao IN ('PENDENTE', 'EXTRAIDO', 'SEM_FATO', 'FALHOU')),
    tentativas     INTEGER       NOT NULL DEFAULT 0,
    fatos          INTEGER       NOT NULL DEFAULT 0,
    erro           VARCHAR(300),
    modelo         VARCHAR(80),
    versao_prompt  VARCHAR(80),
    criado_em      TIMESTAMPTZ   NOT NULL,
    processado_em  TIMESTAMPTZ,
    CONSTRAINT fk_texto_fonte FOREIGN KEY (fonte_id, clube_id) REFERENCES fonte_dados (id, clube_id),
    CONSTRAINT uq_texto_chave UNIQUE (fonte_id, chave),
    CONSTRAINT ck_texto_processado CHECK (situacao = 'PENDENTE' OR texto IS NULL)
);
CREATE INDEX ix_texto_coletado_clube ON texto_coletado (clube_id);
CREATE INDEX ix_texto_coletado_pendente ON texto_coletado (clube_id, criado_em) WHERE situacao = 'PENDENTE';
CREATE INDEX ix_texto_coletado_coleta ON texto_coletado (coleta_id);
SELECT habilitar_isolamento_por_clube('texto_coletado');

-- O extrator percorre os clubes com texto pendente.
CREATE FUNCTION extracao_clubes_com_textos_pendentes()
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM texto_coletado WHERE situacao = 'PENDENTE'
$$;
REVOKE ALL ON FUNCTION extracao_clubes_com_textos_pendentes() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION extracao_clubes_com_textos_pendentes() TO ${app_role};
