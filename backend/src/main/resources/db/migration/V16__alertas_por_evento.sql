-- T018: alertas por evento (ADR 0010). Caixa de saída de eventos, estado da fadiga por atleta e os
-- novos tipos de alerta (fadiga, falha de coleta e fontes em conflito).

-- Caixa de saída: o evento é gravado na mesma transação do fato e publicado na fila depois do
-- commit. Nulo em publicado_em = ainda não confirmado pelo broker (o agendador publica de novo).
CREATE TABLE evento_saida (
    id           UUID PRIMARY KEY,
    clube_id     UUID         NOT NULL REFERENCES clube (id),
    nome         VARCHAR(80)  NOT NULL,
    conteudo     TEXT         NOT NULL,
    criado_em    TIMESTAMPTZ  NOT NULL,
    publicado_em TIMESTAMPTZ
);
CREATE INDEX ix_evento_saida_clube ON evento_saida (clube_id);
CREATE INDEX ix_evento_saida_pendente ON evento_saida (clube_id, criado_em) WHERE publicado_em IS NULL;
SELECT habilitar_isolamento_por_clube('evento_saida');

CREATE FUNCTION eventos_clubes_com_saida_pendente(antes TIMESTAMPTZ)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM evento_saida WHERE publicado_em IS NULL AND criado_em < antes
$$;
REVOKE ALL ON FUNCTION eventos_clubes_com_saida_pendente(TIMESTAMPTZ) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION eventos_clubes_com_saida_pendente(TIMESTAMPTZ) TO ${app_role};

-- Último nível de fadiga conhecido de cada atleta: o monitor compara com a avaliação nova e publica
-- FadigaAlterada só quando o nível muda.
CREATE TABLE fadiga_atleta (
    atleta_id    UUID        PRIMARY KEY,
    clube_id     UUID        NOT NULL REFERENCES clube (id),
    nivel        VARCHAR(15) NOT NULL CHECK (nivel IN ('NAO_CALCULADO', 'BAIXA', 'MEDIA', 'ALTA')),
    -- Quando o atleta chegou a este nível.
    desde        TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_fadiga_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_fadiga_atleta_clube ON fadiga_atleta (clube_id);
SELECT habilitar_isolamento_por_clube('fadiga_atleta');

-- O monitor de fadiga reavalia todos os clubes periodicamente (a janela anda com o tempo).
CREATE FUNCTION fadiga_clubes_com_atletas()
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM atleta
$$;
REVOKE ALL ON FUNCTION fadiga_clubes_com_atletas() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION fadiga_clubes_com_atletas() TO ${app_role};

ALTER TABLE regra_alerta DROP CONSTRAINT regra_alerta_tipo_check;
ALTER TABLE regra_alerta ADD CONSTRAINT regra_alerta_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO'));
ALTER TABLE notificacao DROP CONSTRAINT notificacao_tipo_check;
ALTER TABLE notificacao ADD CONSTRAINT notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO'));
ALTER TABLE preferencia_notificacao DROP CONSTRAINT preferencia_notificacao_tipo_check;
ALTER TABLE preferencia_notificacao ADD CONSTRAINT preferencia_notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO'));
-- Mensagem de fadiga e de conflito traz o motivo inteiro.
ALTER TABLE notificacao ALTER COLUMN mensagem TYPE VARCHAR(1000);
