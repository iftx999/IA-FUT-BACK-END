# T005 · Atletas e contratos

- **Fase:** 1
- **Depende de:** T003
- **Status:** em andamento

## Contexto

Elenco é a base de quase todos os outros módulos. O gate da fase 1 é "dados do elenco validados pelo clube".

## Objetivo

Cadastro e consulta do elenco, com contrato e status.

## Escopo

- Entidades Atleta (nome, posição, data de nascimento, status, ativo) e Contrato (início, fim).
- Posições: goleiro, lateral direito, lateral esquerdo, zagueiro, volante, meio-campo, meia atacante, ponta esquerda, ponta direita, centroavante.
- Status derivado, nunca digitado: APTO, LESIONADO, SUSPENSO, PENDURADO, EM_RETORNO. Nesta tarefa, o status é sempre APTO. As tarefas T007 e T008 passam a calculá-lo. Deixar o cálculo em um único ponto do domínio, pronto para receber as regras.
- API REST de CRUD com paginação, filtro por posição e status e busca por nome.
- Dados de contrato visíveis apenas para GESTOR.
- Tela de lista do elenco e tela de detalhe/edição, com o perfil sem permissão não vendo os campos de contrato.
- Exclusão lógica (inativar), nunca apagar atleta com histórico.

## Fora de escopo

- Cartões (T007), lesões (T008), carga de treino (fase 2), foto do atleta.

## Critérios de aceite

- [x] CRUD de atleta funciona e respeita o isolamento por clube.
- [x] Contrato só aparece para GESTOR, tanto na API quanto na tela.
- [x] Filtros e busca funcionam com paginação.
- [x] Inativar atleta o tira das listas ativas sem perder histórico.
- [x] O status do atleta é calculado em um único serviço de domínio.

## Testes

- Unitários do serviço de status.
- Integração: CRUD, filtros, permissão de contrato por perfil e isolamento entre clubes.

## Notas de implementação

- Permissões (confirmadas pelo responsável do produto em 2026-12-07): todos os perfis leem o elenco; só o GESTOR cadastra, edita, inativa/reativa e acessa o contrato.
- Contrato em recurso próprio (`/api/v1/atletas/{id}/contrato`, só GESTOR), um contrato vigente por atleta. Nenhuma outra resposta da API traz dados de contrato. Uma FK composta garante que o contrato e o atleta são do mesmo clube.
- Status: ponto único em `CalculadoraDeStatus` (domínio) via `StatusDoAtletaServico` (em lote, sem N+1). Hoje sempre APTO; T007 e T008 acrescentam fatos em `SituacaoDoAtleta`.
- O filtro por status é aplicado em memória, depois dos filtros de banco, porque o status é derivado. Isso é adequado ao tamanho de um elenco (dezenas de atletas).
- Busca por nome ignora acentos e maiúsculas (coluna `nome_busca`).
- Inativação: `POST /{id}/inativar` e `/{id}/reativar`. A lista padrão mostra só ativos; `ativo=false` mostra os inativos.
- Conferência visual no celular feita (390px). Pendente: execução no CI (o repositório ainda não tem remoto).

## Definição de pronto

Critérios marcados, OpenAPI atualizado, telas utilizáveis no celular.
