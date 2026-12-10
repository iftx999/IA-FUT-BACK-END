# T003 · Clube e isolamento multi-clube (RLS)

- **Fase:** 1
- **Depende de:** T002
- **Status:** em andamento

## Contexto

Cada clube é um tenant. Um clube nunca pode ver dados de outro. O isolamento é aplicado em duas camadas: filtro na aplicação e Row-Level Security no PostgreSQL.

## Objetivo

Cadastro de clube, vínculo do usuário ao clube e isolamento garantido pelo banco.

## Escopo

- Entidade Time (global) e Clube (tenant) referenciando um Time. Ver `docs/02-modelo-de-dados.md`.
- Usuário passa a pertencer a um clube (`clube_id`).
- Contexto do clube por requisição, extraído do token. Aplicar no banco com `SET LOCAL` de uma variável de sessão por transação.
- Políticas de RLS na tabela de usuários e um modelo reutilizável para as tabelas seguintes (migração padrão que habilita RLS e cria a política por `clube_id`).
- Endpoint e tela para o GESTOR ver e editar os dados básicos do seu clube (nome e série).
- Convenção documentada para toda nova tabela de negócio: `clube_id` obrigatório e RLS habilitada.

## Fora de escopo

- Tema do clube (T004), criação de clubes por autoatendimento.

## Critérios de aceite

- [x] Usuário do clube A não lê nem altera dados do clube B, nem forçando IDs na URL.
- [x] Mesmo uma consulta sem filtro na aplicação não vaza dados de outro clube (RLS ativa).
- [x] Requisição sem contexto de clube não retorna dados de negócio.
- [x] Existe uma checklist ou teste que falha se uma tabela de negócio nova não tiver RLS.

## Testes

- Integração com Testcontainers: dois clubes, dois usuários, tentativa de acesso cruzado em leitura, escrita e exclusão.
- Teste que percorre as tabelas com `clube_id` e confere que RLS está habilitada.

## Notas de implementação

- ADR: `docs/adr/0003-isolamento-multi-clube.md`. Convenção em `docs/02-modelo-de-dados.md` e no `CLAUDE.md`.
- Endpoints: `GET /api/v1/clube` (todos os perfis, para o tema da T004) e `PUT /api/v1/clube` (GESTOR). `GET /api/v1/usuarios/{id}` (GESTOR) foi criado para provar o caso de "forçar IDs na URL".
- Testes: `IsolamentoPorClubeIT` (API e SQL cru com dois clubes), `CoberturaDeRlsIT` (convenção e papel do banco), `MatrizDePerfisIT` e `ContextoDeClubeAtualTest`.
- Clubes são criados por `ProvisionamentoDeClube` (seed e testes). Não há endpoint de criação: autoatendimento está fora de escopo.
- Pendente: execução no CI (repositório ainda não está no GitHub).

## Definição de pronto

Critérios marcados e ADR curto em `docs/adr/` registrando a estratégia de isolamento.
