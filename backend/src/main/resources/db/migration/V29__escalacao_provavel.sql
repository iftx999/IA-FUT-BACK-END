-- T029: escalação provável do adversário. Ver docs/04-ia-adversario.md.

-- A escalação que o time usou no jogo vira fato verificado (importação da API-Football).
ALTER TABLE fato_verificado DROP CONSTRAINT fato_verificado_tipo_check;
ALTER TABLE fato_verificado ADD CONSTRAINT fato_verificado_tipo_check CHECK (tipo IN
    ('RESULTADO', 'CARTAO', 'PENALTI', 'ESCALACAO', 'SUSPENSAO', 'LESAO_INFORMADA', 'RETORNO',
     'PROVAVEL_ESCALACAO', 'MUDANCA_TATICA'));

-- A escalação provável é calculada na consulta. Aqui fica só o que o monitor viu por último (formação e
-- titulares), para avisar uma vez quando mudar. Cada mudança é uma versão nova.
CREATE TABLE escalacao_provavel_vista (
    id           UUID PRIMARY KEY,
    clube_id     UUID        NOT NULL REFERENCES clube (id),
    partida_id   UUID        NOT NULL REFERENCES partida (id),
    versao       INTEGER     NOT NULL CHECK (versao >= 1),
    formacao     VARCHAR(20),
    titulares    TEXT[]      NOT NULL,
    vista_em     TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_escalacao_provavel_vista UNIQUE (clube_id, partida_id, versao)
);
CREATE INDEX ix_escalacao_provavel_vista_clube ON escalacao_provavel_vista (clube_id);
SELECT habilitar_isolamento_por_clube('escalacao_provavel_vista');

-- Clubes com jogo pela frente, para o monitor (que roda sem clube no contexto).
CREATE FUNCTION escalacao_provavel_clubes_com_jogo()
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM partida WHERE situacao = 'AGENDADA' AND data_hora > now()
$$;
REVOKE ALL ON FUNCTION escalacao_provavel_clubes_com_jogo() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION escalacao_provavel_clubes_com_jogo() TO ${app_role};

ALTER TABLE regra_alerta DROP CONSTRAINT regra_alerta_tipo_check;
ALTER TABLE regra_alerta ADD CONSTRAINT regra_alerta_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO'));
ALTER TABLE notificacao DROP CONSTRAINT notificacao_tipo_check;
ALTER TABLE notificacao ADD CONSTRAINT notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO'));
ALTER TABLE preferencia_notificacao DROP CONSTRAINT preferencia_notificacao_tipo_check;
ALTER TABLE preferencia_notificacao ADD CONSTRAINT preferencia_notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO'));
