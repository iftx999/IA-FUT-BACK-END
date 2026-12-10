-- T037: convite, desativação, troca e recuperação de senha, limite de tentativas e trilha dos usuários.
-- Ver docs/adr/0017-convite-e-recuperacao-de-senha.md.

-- Quem foi convidado e ainda não definiu a senha fica com convite_pendente e ativo = false. A senha_hash
-- de convidado é o hash de um valor aleatório descartado: nenhuma senha confere com ele.
ALTER TABLE usuario ADD COLUMN convite_pendente BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE usuario ADD COLUMN senha_definida_em TIMESTAMPTZ;
UPDATE usuario SET senha_definida_em = criado_em;
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_convite CHECK (NOT (convite_pendente AND ativo));

DROP FUNCTION autenticacao_usuario_por_email(TEXT);
DROP FUNCTION autenticacao_usuario_por_id(UUID);

CREATE FUNCTION autenticacao_usuario_por_email(p_email TEXT)
    RETURNS TABLE (id UUID, clube_id UUID, nome VARCHAR, email VARCHAR, senha_hash VARCHAR, perfil VARCHAR,
                   ativo BOOLEAN, convite_pendente BOOLEAN, senha_definida_em TIMESTAMPTZ)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$ SELECT u.id, u.clube_id, u.nome, u.email, u.senha_hash, u.perfil, u.ativo, u.convite_pendente, u.senha_definida_em
      FROM usuario u WHERE u.email = p_email $$;

CREATE FUNCTION autenticacao_usuario_por_id(p_id UUID)
    RETURNS TABLE (id UUID, clube_id UUID, nome VARCHAR, email VARCHAR, senha_hash VARCHAR, perfil VARCHAR,
                   ativo BOOLEAN, convite_pendente BOOLEAN, senha_definida_em TIMESTAMPTZ)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$ SELECT u.id, u.clube_id, u.nome, u.email, u.senha_hash, u.perfil, u.ativo, u.convite_pendente, u.senha_definida_em
      FROM usuario u WHERE u.id = p_id $$;

REVOKE ALL ON FUNCTION autenticacao_usuario_por_email(TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION autenticacao_usuario_por_id(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION autenticacao_usuario_por_email(TEXT) TO ${app_role};
GRANT EXECUTE ON FUNCTION autenticacao_usuario_por_id(UUID) TO ${app_role};

-- Link de uso único para definir a senha (convite ou recuperação). Global como token_renovacao: é lido
-- antes do login, quando ainda não há clube. Só o hash fica no banco.
CREATE TABLE token_de_senha (
    id           UUID PRIMARY KEY,
    usuario_id   UUID        NOT NULL REFERENCES usuario (id),
    tipo         VARCHAR(20) NOT NULL CHECK (tipo IN ('CONVITE', 'RECUPERACAO')),
    hash         VARCHAR(64) NOT NULL,
    criado_em    TIMESTAMPTZ NOT NULL,
    expira_em    TIMESTAMPTZ NOT NULL,
    -- Usado, substituído por outro ou cancelado.
    encerrado_em TIMESTAMPTZ,
    CONSTRAINT uq_token_de_senha_hash UNIQUE (hash)
);
CREATE INDEX ix_token_de_senha_usuario ON token_de_senha (usuario_id);
CREATE INDEX ix_token_de_senha_expira ON token_de_senha (expira_em);
CREATE INDEX ix_token_renovacao_expira ON token_renovacao (expira_em);

-- Tentativas de login e pedidos de e-mail, para o limite. Global: o e-mail digitado pode nem existir. A
-- chave é o hash do e-mail, para a tabela não virar uma lista de e-mails.
CREATE TABLE tentativa_de_acesso (
    id          UUID PRIMARY KEY,
    tipo        VARCHAR(20) NOT NULL CHECK (tipo IN ('SENHA', 'RECUPERACAO', 'CONVITE')),
    chave       VARCHAR(64) NOT NULL,
    ocorrida_em TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_tentativa_de_acesso ON tentativa_de_acesso (tipo, chave, ocorrida_em DESC);
CREATE INDEX ix_tentativa_de_acesso_quando ON tentativa_de_acesso (ocorrida_em);

-- Trilha de quem mexeu em cada usuário: só inserção. Sem autor: a própria pessoa pelo link, ou a plataforma.
CREATE TABLE evento_de_usuario (
    id             UUID PRIMARY KEY,
    clube_id       UUID        NOT NULL REFERENCES clube (id),
    usuario_id     UUID        NOT NULL REFERENCES usuario (id),
    autor_id       UUID        REFERENCES usuario (id),
    tipo           VARCHAR(30) NOT NULL,
    perfil_antes   VARCHAR(30),
    perfil_depois  VARCHAR(30),
    ocorrido_em    TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_evento_de_usuario ON evento_de_usuario (clube_id, usuario_id, ocorrido_em DESC);
SELECT habilitar_isolamento_por_clube('evento_de_usuario');
REVOKE UPDATE, DELETE ON evento_de_usuario FROM ${app_role};
