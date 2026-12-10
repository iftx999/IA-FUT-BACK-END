-- T031: canal WhatsApp. Ver docs/05-notificacoes.md e docs/adr/0016-provedor-de-whatsapp.md.

-- Só vale com consentimento ativo; por isso nasce desligado em todo tipo de alerta.
ALTER TABLE preferencia_notificacao ADD COLUMN whatsapp BOOLEAN NOT NULL DEFAULT false;

-- Consentimento (opt-in) de cada usuário: quando pediu, quando confirmou, com que texto e como saiu. A
-- linha nunca se apaga, mas ao encerrar o número é descartado (ficam os 4 últimos dígitos).
CREATE TABLE whatsapp_consentimento (
    id                UUID PRIMARY KEY,
    clube_id          UUID        NOT NULL REFERENCES clube (id),
    usuario_id        UUID        NOT NULL REFERENCES usuario (id),
    -- AES-GCM com a chave do ambiente. Nunca em texto puro.
    telefone_cifrado  BYTEA,
    -- HMAC do número, para achar de quem é a resposta "SAIR" sem decifrar a tabela.
    telefone_indice   CHAR(64),
    telefone_final    CHAR(4)     NOT NULL,
    origem            VARCHAR(30) NOT NULL CHECK (origem IN ('TELA_DE_PREFERENCIAS')),
    termo_versao      INTEGER     NOT NULL CHECK (termo_versao >= 1),
    pedido_em         TIMESTAMPTZ NOT NULL,
    codigo_resumo     CHAR(64)    NOT NULL,
    codigo_expira_em  TIMESTAMPTZ NOT NULL,
    codigo_tentativas INTEGER     NOT NULL DEFAULT 0,
    confirmado_em     TIMESTAMPTZ,
    encerrado_em      TIMESTAMPTZ,
    encerrado_por     VARCHAR(30) CHECK (encerrado_por IN
        ('TELA_DE_PREFERENCIAS', 'RESPOSTA_NO_WHATSAPP', 'TROCA_DE_NUMERO', 'NOVO_PEDIDO')),
    CHECK ((encerrado_em IS NULL) = (encerrado_por IS NULL)),
    CHECK ((encerrado_em IS NULL) = (telefone_cifrado IS NOT NULL)),
    CHECK ((encerrado_em IS NULL) = (telefone_indice IS NOT NULL))
);
CREATE INDEX ix_whatsapp_consentimento_clube ON whatsapp_consentimento (clube_id);
CREATE INDEX ix_whatsapp_consentimento_usuario ON whatsapp_consentimento (usuario_id, pedido_em);
CREATE INDEX ix_whatsapp_consentimento_indice ON whatsapp_consentimento (telefone_indice)
    WHERE encerrado_em IS NULL;
CREATE UNIQUE INDEX uq_whatsapp_consentimento_ativo ON whatsapp_consentimento (usuario_id)
    WHERE encerrado_em IS NULL AND confirmado_em IS NOT NULL;
CREATE UNIQUE INDEX uq_whatsapp_consentimento_pendente ON whatsapp_consentimento (usuario_id)
    WHERE encerrado_em IS NULL AND confirmado_em IS NULL;
SELECT habilitar_isolamento_por_clube('whatsapp_consentimento');

-- Uma linha por mensagem: fila e registro de entrega. Sem número e sem texto.
CREATE TABLE whatsapp_envio (
    id             UUID PRIMARY KEY,
    clube_id       UUID        NOT NULL REFERENCES clube (id),
    usuario_id     UUID        NOT NULL REFERENCES usuario (id),
    -- Nulo na mensagem do código de confirmação.
    notificacao_id UUID REFERENCES notificacao (id),
    modelo         VARCHAR(60) NOT NULL,
    situacao       VARCHAR(20) NOT NULL CHECK (situacao IN
        ('PENDENTE', 'ENVIADO', 'ENTREGUE', 'LIDO', 'FALHOU', 'BLOQUEADO', 'CANCELADO')),
    enviar_em      TIMESTAMPTZ NOT NULL,
    tentativas     INTEGER     NOT NULL DEFAULT 0,
    -- Código do motivo (do provedor ou nosso), nunca a mensagem de erro.
    motivo         VARCHAR(60),
    id_no_provedor VARCHAR(200),
    atualizado_em  TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_whatsapp_envio_notificacao UNIQUE (notificacao_id)
);
CREATE INDEX ix_whatsapp_envio_clube ON whatsapp_envio (clube_id, atualizado_em);
CREATE INDEX ix_whatsapp_envio_pendente ON whatsapp_envio (clube_id, enviar_em) WHERE situacao = 'PENDENTE';
CREATE UNIQUE INDEX uq_whatsapp_envio_provedor ON whatsapp_envio (id_no_provedor) WHERE id_no_provedor IS NOT NULL;
SELECT habilitar_isolamento_por_clube('whatsapp_envio');

-- Mensagens do clube em cada dia (fuso de São Paulo), para o limite de custo.
CREATE TABLE whatsapp_uso_diario (
    clube_id  UUID    NOT NULL REFERENCES clube (id),
    dia       DATE    NOT NULL,
    mensagens INTEGER NOT NULL CHECK (mensagens >= 0),
    PRIMARY KEY (clube_id, dia)
);
SELECT habilitar_isolamento_por_clube('whatsapp_uso_diario');

-- O agendador e o retorno do provedor rodam sem clube no contexto: estas funções dizem só de que clube é.
CREATE FUNCTION whatsapp_clubes_com_envio_devido(agora TIMESTAMPTZ)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM whatsapp_envio WHERE situacao = 'PENDENTE' AND enviar_em <= agora
$$;
REVOKE ALL ON FUNCTION whatsapp_clubes_com_envio_devido(TIMESTAMPTZ) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION whatsapp_clubes_com_envio_devido(TIMESTAMPTZ) TO ${app_role};

CREATE FUNCTION whatsapp_clube_do_envio(id_externo TEXT)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT clube_id FROM whatsapp_envio WHERE id_no_provedor = id_externo
$$;
REVOKE ALL ON FUNCTION whatsapp_clube_do_envio(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION whatsapp_clube_do_envio(TEXT) TO ${app_role};

CREATE FUNCTION whatsapp_clubes_do_telefone(indice TEXT)
    RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT DISTINCT clube_id FROM whatsapp_consentimento WHERE telefone_indice = indice AND encerrado_em IS NULL
$$;
REVOKE ALL ON FUNCTION whatsapp_clubes_do_telefone(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION whatsapp_clubes_do_telefone(TEXT) TO ${app_role};

-- Aviso ao gestor quando o limite de mensagens está perto ou foi atingido.
ALTER TABLE regra_alerta DROP CONSTRAINT regra_alerta_tipo_check;
ALTER TABLE regra_alerta ADD CONSTRAINT regra_alerta_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO', 'LIMITE_WHATSAPP'));
ALTER TABLE notificacao DROP CONSTRAINT notificacao_tipo_check;
ALTER TABLE notificacao ADD CONSTRAINT notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO', 'LIMITE_WHATSAPP'));
ALTER TABLE preferencia_notificacao DROP CONSTRAINT preferencia_notificacao_tipo_check;
ALTER TABLE preferencia_notificacao ADD CONSTRAINT preferencia_notificacao_tipo_check CHECK (tipo IN
    ('PENDURADO', 'SUSPENSAO', 'LESAO', 'RETORNO', 'FADIGA', 'FALHA_DE_COLETA', 'FONTES_EM_CONFLITO',
     'RELATORIO_PRONTO', 'RELATORIO_ATUALIZADO', 'RELATORIO_AUTOMATICO', 'ESCALACAO', 'LIMITE_WHATSAPP'));
