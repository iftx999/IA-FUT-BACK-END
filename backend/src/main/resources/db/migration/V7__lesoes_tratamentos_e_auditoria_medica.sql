-- T008: lesões, tratamentos e trilha de acesso ao dado clínico (ADR 0006).
-- Dado de saúde (LGPD, art. 11): só o perfil MEDICO lê e altera, e toda leitura fica registrada.

CREATE TABLE lesao (
    id               UUID PRIMARY KEY,
    clube_id         UUID         NOT NULL REFERENCES clube (id),
    atleta_id        UUID         NOT NULL,
    tipo             VARCHAR(120) NOT NULL,
    data             DATE         NOT NULL,
    previsao_retorno DATE,
    situacao         VARCHAR(12)  NOT NULL CHECK (situacao IN ('ATIVA', 'EM_RETORNO', 'LIBERADA')),
    liberada_em      DATE,
    criado_em        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_lesao_id_clube UNIQUE (id, clube_id),
    CONSTRAINT fk_lesao_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id),
    CONSTRAINT ck_lesao_previsao CHECK (previsao_retorno IS NULL OR previsao_retorno >= data),
    CONSTRAINT ck_lesao_liberada CHECK ((situacao = 'LIBERADA') = (liberada_em IS NOT NULL))
);
CREATE INDEX ix_lesao_clube ON lesao (clube_id);
CREATE INDEX ix_lesao_atleta ON lesao (atleta_id);
-- O status do elenco consulta só as lesões em aberto.
CREATE INDEX ix_lesao_aberta ON lesao (clube_id, atleta_id) WHERE situacao <> 'LIBERADA';
SELECT habilitar_isolamento_por_clube('lesao');

CREATE TABLE tratamento (
    id            UUID PRIMARY KEY,
    clube_id      UUID         NOT NULL REFERENCES clube (id),
    lesao_id      UUID         NOT NULL,
    protocolo     VARCHAR(500) NOT NULL,
    inicio        DATE         NOT NULL,
    fim           DATE,
    responsavel   VARCHAR(120) NOT NULL,
    criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_tratamento_lesao FOREIGN KEY (lesao_id, clube_id) REFERENCES lesao (id, clube_id),
    CONSTRAINT ck_tratamento_periodo CHECK (fim IS NULL OR fim >= inicio)
);
CREATE INDEX ix_tratamento_clube ON tratamento (clube_id);
CREATE INDEX ix_tratamento_lesao ON tratamento (lesao_id);
SELECT habilitar_isolamento_por_clube('tratamento');

-- Trilha de auditoria: só inserção. Sem conteúdo clínico, apenas quem leu o detalhe de qual atleta.
CREATE TABLE acesso_dado_medico (
    id          UUID PRIMARY KEY,
    clube_id    UUID        NOT NULL REFERENCES clube (id),
    usuario_id  UUID        NOT NULL REFERENCES usuario (id),
    atleta_id   UUID        NOT NULL,
    acessado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_acesso_atleta FOREIGN KEY (atleta_id, clube_id) REFERENCES atleta (id, clube_id)
);
CREATE INDEX ix_acesso_dado_medico_clube ON acesso_dado_medico (clube_id, acessado_em DESC);
CREATE INDEX ix_acesso_dado_medico_atleta ON acesso_dado_medico (atleta_id);
SELECT habilitar_isolamento_por_clube('acesso_dado_medico');
-- A aplicação não altera nem apaga a trilha.
REVOKE UPDATE, DELETE ON acesso_dado_medico FROM ${app_role};
