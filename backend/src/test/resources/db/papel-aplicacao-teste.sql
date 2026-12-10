-- Mesmo papel do ambiente local (infra/postgres): a aplicação nos testes também fica sujeita à RLS.
CREATE ROLE gestao_app LOGIN PASSWORD 'gestao_app' NOSUPERUSER NOBYPASSRLS NOCREATEDB NOCREATEROLE;
