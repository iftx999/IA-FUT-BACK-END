# ADR 0003 · Isolamento multi-clube com RLS e contexto por transação

- **Data:** 2026-12-07
- **Status:** aceita

## Contexto

Cada clube é um tenant e nunca pode ver dados de outro (T003). O isolamento precisa de duas camadas: filtro na aplicação e Row-Level Security no PostgreSQL. A segunda tem de proteger mesmo quando a primeira falhar (consulta esquecida sem filtro, SQL cru).

Duas armadilhas do PostgreSQL pesaram no desenho:

- **Superusuário e papéis com BYPASSRLS ignoram a RLS.** O dono da tabela também ignora, a menos que a tabela use `FORCE ROW LEVEL SECURITY`. Tanto o ambiente local quanto o Testcontainers conectavam como superusuário: a RLS existiria, mas não valeria.
- **O login acontece antes de existir um clube no contexto.**

## Opções consideradas

1. Banco ou schema por clube: isolamento físico forte, mas multiplica migrações e conexões, e complica relatórios da plataforma.
2. Só filtro na aplicação: simples, mas um único esquecimento vaza dados.
3. Coluna `clube_id` + RLS, com o clube aplicado por transação, e a aplicação conectando com um papel sem privilégios especiais.

## Decisão

Opção 3.

- **Dois papéis no banco.** O administrador (`DB_ADMIN_USER`) é dono das tabelas e só o Flyway o usa. O papel da aplicação (`DB_USER`, padrão `gestao_app`) não é superusuário, não tem BYPASSRLS e não é dono de nada. A infraestrutura cria esse papel (`infra/postgres/` no ambiente local). A migração V3 só concede os privilégios, inclusive para tabelas futuras (`ALTER DEFAULT PRIVILEGES`).
- **Contexto por transação.** O `GerenciadorDeTransacaoComClube` (um `JpaTransactionManager`) executa `set_config('app.clube_id', <clube>, true)` ao abrir cada transação. É o equivalente a `SET LOCAL`: o valor some no commit ou rollback, então a conexão volta limpa ao pool. O clube vem da claim `clube` do JWT ou, em tarefas internas, de `ContextoDeClube.executarComo(...)`.
- **Políticas.** `app_clube_atual()` lê a variável (NULL se ausente). Toda tabela de negócio tem `USING` e `WITH CHECK` com `clube_id = app_clube_atual()`. Sem contexto, nada é visível nem gravável. Não é possível inserir uma linha em outro clube nem mover uma linha para ele.
- **Modelo reutilizável.** Toda migração que cria tabela de negócio chama `SELECT habilitar_isolamento_por_clube('tabela');`.
- **Filtro na aplicação também.** Portas e repositórios recebem o `clubeId` e filtram explicitamente (`findByIdAndClubeId`, por exemplo). Recurso de outro clube responde 404, igual a inexistente.
- **Autenticação.** Duas funções `SECURITY DEFINER` (`autenticacao_usuario_por_email` e `autenticacao_usuario_por_id`) leem o usuário ignorando a RLS. Só o papel da aplicação pode executá-las, e só o fluxo de login e renovação as usa.
- **Tabelas globais.** `time_futebol` (times, base de clubes e adversários), `token_renovacao` (sessão, lida antes de haver clube) e `flyway_schema_history` não têm `clube_id`. O próprio `clube` é isolado pela coluna `id`.
- **Rede de proteção.** `CoberturaDeRlsIT` falha se:
  - uma tabela nova não tiver `clube_id` e não estiver na lista justificada de globais;
  - uma tabela com `clube_id` não tiver RLS e política;
  - a aplicação conectar com um papel que ignore a RLS.

## Consequências

- Toda consulta de negócio precisa acontecer dentro de uma transação. Fora dela não há contexto, e o resultado vem vazio, o que é seguro por padrão.
- Ambientes novos precisam criar o papel da aplicação antes da primeira migração. A V3 falha com mensagem clara se ele não existir.
- Volumes locais anteriores à V3 precisam ser recriados (`docker compose down -v`).
- A RLS é defesa em profundidade contra erros da aplicação. Ela não protege contra quem já controla a aplicação, que pode definir `app.clube_id` livremente.
- O banco de cada clube não é fisicamente separado. Se um cliente exigir isso por contrato, a decisão será revista.
