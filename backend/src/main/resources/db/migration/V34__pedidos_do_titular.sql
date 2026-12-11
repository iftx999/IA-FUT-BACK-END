-- T040: pedidos do atleta sobre os próprios dados (LGPD, art. 18). Ver docs/15-dados-pessoais.md.

CREATE TABLE pedido_do_titular (
    id             UUID PRIMARY KEY,
    clube_id       UUID         NOT NULL REFERENCES clube (id),
    atleta_id      UUID         NOT NULL,
    tipo           VARCHAR(10)  NOT NULL CHECK (tipo IN ('ACESSO', 'CORRECAO')),
    -- Texto livre, sem dado clínico: é lido pelo GESTOR.
    detalhe        VARCHAR(500),
    recebido_em    DATE         NOT NULL,
    -- Gravado no registro: mudar a configuração não mexe nos pedidos que já chegaram.
    prazo          DATE         NOT NULL,
    registrado_por UUID         NOT NULL REFERENCES usuario (id),
    registrado_em  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    situacao       VARCHAR(10)  NOT NULL CHECK (situacao IN ('ABERTO', 'ATENDIDO', 'RECUSADO')),
    resposta       VARCHAR(500),
    concluido_por  UUID REFERENCES usuario (id),
    concluido_em   TIMESTAMPTZ,
    CONSTRAINT fk_pedido_do_titular_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT ck_pedido_do_titular_prazo CHECK (prazo >= recebido_em),
    CONSTRAINT ck_pedido_do_titular_correcao CHECK (tipo <> 'CORRECAO' OR detalhe IS NOT NULL),
    CONSTRAINT ck_pedido_do_titular_conclusao CHECK (
        (situacao = 'ABERTO') = (resposta IS NULL)
        AND (situacao = 'ABERTO') = (concluido_por IS NULL)
        AND (situacao = 'ABERTO') = (concluido_em IS NULL))
);
CREATE INDEX ix_pedido_do_titular_clube ON pedido_do_titular (clube_id, situacao, prazo);
CREATE INDEX ix_pedido_do_titular_atleta ON pedido_do_titular (atleta_id);
SELECT habilitar_isolamento_por_clube('pedido_do_titular');
-- É a prova de que o clube respondeu: a aplicação só preenche a conclusão e nunca apaga.
REVOKE UPDATE, DELETE ON pedido_do_titular FROM ${app_role};
GRANT UPDATE (situacao, resposta, concluido_por, concluido_em) ON pedido_do_titular TO ${app_role};
