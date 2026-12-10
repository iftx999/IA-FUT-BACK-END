-- T010: regras de alerta por clube, notificações por usuário (painel e e-mail) e preferências.

CREATE TABLE regra_alerta (
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    tipo          VARCHAR(20)  NOT NULL CHECK (tipo IN ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO')),
    prioridade    VARCHAR(12)  NOT NULL CHECK (prioridade IN ('CRITICO', 'ATENCAO', 'INFORMATIVO')),
    -- Perfis destinatários separados por vírgula (ex.: COMISSAO_TECNICA,GESTOR).
    destinatarios VARCHAR(200) NOT NULL,
    ativa         BOOLEAN      NOT NULL,
    atualizada_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (clube_id, tipo)
);
SELECT habilitar_isolamento_por_clube('regra_alerta');

CREATE TABLE notificacao (
    id               UUID PRIMARY KEY,
    clube_id         UUID         NOT NULL REFERENCES clube (id),
    usuario_id       UUID         NOT NULL REFERENCES usuario (id),
    tipo             VARCHAR(20)  NOT NULL CHECK (tipo IN ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO')),
    prioridade       VARCHAR(12)  NOT NULL CHECK (prioridade IN ('CRITICO', 'ATENCAO', 'INFORMATIVO')),
    atleta_id        UUID,
    -- Identifica o fato: o mesmo fato nunca gera duas notificações ao mesmo usuário.
    chave            VARCHAR(200) NOT NULL,
    titulo           VARCHAR(200) NOT NULL,
    mensagem         VARCHAR(500) NOT NULL,
    painel           BOOLEAN      NOT NULL,
    criada_em        TIMESTAMPTZ  NOT NULL,
    lida_em          TIMESTAMPTZ,
    email_enviar_em  TIMESTAMPTZ,
    email_enviado_em TIMESTAMPTZ,
    email_tentativas SMALLINT     NOT NULL DEFAULT 0,
    CONSTRAINT uq_notificacao_fato UNIQUE (usuario_id, chave),
    CONSTRAINT fk_notificacao_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_notificacao_clube ON notificacao (clube_id);
CREATE INDEX ix_notificacao_painel ON notificacao (usuario_id, criada_em DESC) WHERE painel;
CREATE INDEX ix_notificacao_email_pendente ON notificacao (clube_id, email_enviar_em)
    WHERE email_enviado_em IS NULL AND email_enviar_em IS NOT NULL;
SELECT habilitar_isolamento_por_clube('notificacao');

CREATE TABLE preferencia_notificacao (
    usuario_id UUID        NOT NULL REFERENCES usuario (id),
    clube_id   UUID        NOT NULL REFERENCES clube (id),
    tipo       VARCHAR(20) NOT NULL CHECK (tipo IN ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO')),
    painel     BOOLEAN     NOT NULL,
    email      BOOLEAN     NOT NULL,
    PRIMARY KEY (usuario_id, tipo)
);
CREATE INDEX ix_preferencia_notificacao_clube ON preferencia_notificacao (clube_id);
SELECT habilitar_isolamento_por_clube('preferencia_notificacao');

CREATE TABLE horario_silencioso (
    usuario_id UUID PRIMARY KEY REFERENCES usuario (id),
    clube_id   UUID NOT NULL REFERENCES clube (id),
    inicio     TIME NOT NULL,
    fim        TIME NOT NULL,
    CONSTRAINT ck_horario_silencioso CHECK (inicio <> fim)
);
CREATE INDEX ix_horario_silencioso_clube ON horario_silencioso (clube_id);
SELECT habilitar_isolamento_por_clube('horario_silencioso');

-- O despacho agendado de e-mails roda sem requisição: precisa saber quais clubes têm e-mail
-- vencido, antes de entrar no contexto de cada um. Devolve só ids de clube (SECURITY DEFINER).
CREATE FUNCTION alertas_clubes_com_email_devido(p_agora TIMESTAMPTZ, p_maximo_tentativas INTEGER)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM notificacao
    WHERE email_enviado_em IS NULL AND email_enviar_em <= p_agora AND email_tentativas < p_maximo_tentativas
$$;
REVOKE ALL ON FUNCTION alertas_clubes_com_email_devido(TIMESTAMPTZ, INTEGER) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION alertas_clubes_com_email_devido(TIMESTAMPTZ, INTEGER) TO ${app_role};
