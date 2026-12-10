-- T003: Time (global), Clube (tenant), vínculo do usuário ao clube e isolamento por RLS.
-- Ver docs/adr/0003-isolamento-multi-clube.md.
--
-- A aplicação conecta com o papel ${app_role} (sem superusuário, sem BYPASSRLS, não dono das
-- tabelas). Só assim as políticas de RLS valem para ela. O papel é criado pela infraestrutura
-- (infra/postgres/ no ambiente local); esta migração apenas concede os privilégios.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        RAISE EXCEPTION 'Papel de aplicação "${app_role}" não existe. Crie-o antes de migrar (ver infra/postgres).';
    END IF;
END
$$;

-- Clube do contexto atual, definido por transação pela aplicação (set_config('app.clube_id', ..., true)).
-- Sem contexto, devolve NULL e nenhuma política deixa linha passar.
CREATE FUNCTION app_clube_atual() RETURNS UUID
    LANGUAGE sql STABLE
AS $$ SELECT NULLIF(current_setting('app.clube_id', true), '')::uuid $$;

-- Modelo reutilizável: toda tabela de negócio nova chama esta função na própria migração.
--   SELECT habilitar_isolamento_por_clube('atleta');
CREATE FUNCTION habilitar_isolamento_por_clube(tabela REGCLASS, coluna TEXT DEFAULT 'clube_id') RETURNS VOID
    LANGUAGE plpgsql
AS $$
BEGIN
    EXECUTE format('ALTER TABLE %s ENABLE ROW LEVEL SECURITY', tabela);
    EXECUTE format(
        'CREATE POLICY isolamento_por_clube ON %s USING (%I = app_clube_atual()) WITH CHECK (%I = app_clube_atual())',
        tabela, coluna, coluna);
END
$$;
REVOKE ALL ON FUNCTION habilitar_isolamento_por_clube(REGCLASS, TEXT) FROM PUBLIC;

-- Time é global (sem clube_id): clubes e adversários são times.
CREATE TABLE time_futebol (
    id            UUID PRIMARY KEY,
    nome          VARCHAR(120) NOT NULL,
    sigla         VARCHAR(10)  NOT NULL,
    criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Clube é o tenant. O próprio id é a chave de isolamento.
CREATE TABLE clube (
    id            UUID PRIMARY KEY,
    time_id       UUID         NOT NULL REFERENCES time_futebol (id),
    nome          VARCHAR(120) NOT NULL,
    serie         VARCHAR(1)   NOT NULL CHECK (serie IN ('A', 'B')),
    criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_clube_time UNIQUE (time_id)
);
SELECT habilitar_isolamento_por_clube('clube', 'id');

-- Usuário passa a pertencer a um clube. Falha se já houver usuários sem clube: nesse caso,
-- vincule-os manualmente antes (na fase 1 só existem dados de desenvolvimento).
ALTER TABLE usuario ADD COLUMN clube_id UUID NOT NULL REFERENCES clube (id);
CREATE INDEX ix_usuario_clube ON usuario (clube_id);
SELECT habilitar_isolamento_por_clube('usuario');

-- O login acontece antes de existir contexto de clube. Estas funções leem o usuário ignorando a RLS
-- (SECURITY DEFINER) e só podem ser chamadas pela aplicação. Uso exclusivo da autenticação.
CREATE FUNCTION autenticacao_usuario_por_email(p_email TEXT)
    RETURNS TABLE (id UUID, clube_id UUID, nome VARCHAR, email VARCHAR, senha_hash VARCHAR, perfil VARCHAR, ativo BOOLEAN)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$ SELECT u.id, u.clube_id, u.nome, u.email, u.senha_hash, u.perfil, u.ativo FROM usuario u WHERE u.email = p_email $$;

CREATE FUNCTION autenticacao_usuario_por_id(p_id UUID)
    RETURNS TABLE (id UUID, clube_id UUID, nome VARCHAR, email VARCHAR, senha_hash VARCHAR, perfil VARCHAR, ativo BOOLEAN)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$ SELECT u.id, u.clube_id, u.nome, u.email, u.senha_hash, u.perfil, u.ativo FROM usuario u WHERE u.id = p_id $$;

REVOKE ALL ON FUNCTION autenticacao_usuario_por_email(TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION autenticacao_usuario_por_id(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION autenticacao_usuario_por_email(TEXT) TO ${app_role};
GRANT EXECUTE ON FUNCTION autenticacao_usuario_por_id(UUID) TO ${app_role};

-- Privilégios do papel da aplicação, inclusive para tabelas criadas por migrações futuras.
GRANT USAGE ON SCHEMA public TO ${app_role};
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO ${app_role};
REVOKE ALL ON flyway_schema_history FROM ${app_role};
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ${app_role};
