-- Migração baseline. As entidades de negócio entram a partir da T002/T003.
-- Convenção (ver docs/01-arquitetura.md): toda tabela de negócio tem clube_id,
-- RLS habilitada, chave primária UUID e colunas criado_em/atualizado_em.
COMMENT ON SCHEMA public IS 'Gestão de Futebol com IA';
