# T009 · Campo tático e escalação

- **Fase:** 1
- **Depende de:** T005, T007, T008
- **Status:** em andamento

## Contexto

Tela principal do módulo Tática. Mostra os titulares e os reservas em campo, com status e cartões de cada atleta à vista. Descrição completa em `docs/00-visao.md`.

## Objetivo

Montar e salvar a escalação de cada jogo em um campo visual, com avisos de atletas indisponíveis.

## Escopo

- Formações em **configuração** (arquivo ou tabela com as posições de cada formação), não no código: 4-3-3, 4-4-2 e 3-5-2. Criar uma formação nova não deve exigir mexer em código.
- Entidade Escalação (formação, titulares, reservas) ligada à partida e ao clube.
- Componente Angular do campo em SVG ou CSS, responsivo e usável no celular.
- Cada atleta é um círculo com:
  - posição e nome;
  - selo de cartões amarelos acumulados (2 = pendurado);
  - ícone de status para LESIONADO, SUSPENSO e EM_RETORNO, sem detalhe clínico;
  - anel de fadiga exibido como "não calculado" (a fadiga entra na fase 2).
- Interações: trocar de formação, arrastar atleta do banco para o campo e entre posições, remover do campo, salvar a escalação.
- Avisar na hora ao escalar atleta SUSPENSO, LESIONADO ou PENDURADO.
- Salvar uma escalação por partida e abrir a escalação da partida anterior para comparar.
- Cores de status e do cartão vêm das variáveis fixas (T004). O gramado é neutro.
- Edição restrita a GESTOR e COMISSAO_TECNICA. Demais perfis só visualizam.

## Fora de escopo

- Escalação do adversário (fase 3), posicionamento livre, setas de movimentação, modo "e se", anel de fadiga calculado.

## Critérios de aceite

- [x] Escolher a formação posiciona os 11 espaços conforme a configuração.
- [x] Arrastar atleta do banco para o campo e salvar persiste a escalação da partida.
- [x] Escalar suspenso ou lesionado mostra aviso imediato. Pendurado mostra alerta de atenção.
- [x] Perfil sem permissão de edição não consegue arrastar nem salvar.
- [x] Nenhum dado clínico trafega para esta tela, só o status.
- [x] A tela é usável em largura de celular.

## Notas de implementação

- 2026-12-07: módulo `tatica`. Formações em `backend/src/main/resources/tatica/formacoes.json` (caminho configurável em `gf.tatica.formacoes` / `TATICA_FORMACOES`). A 4-2-3-1 entrou só por esse arquivo, sem código, como pede a definição de pronto.
- Migração V8: `escalacao` (uma por partida e clube) e `escalacao_atleta` (titular por índice da vaga, reserva por ordem no banco), as duas com RLS.
- API: `GET /api/v1/formacoes`, `GET /api/v1/partidas/{id}/escalacao` (traz a salva e a da partida anterior do clube, para comparar) e `PUT /api/v1/partidas/{id}/escalacao` (GESTOR e COMISSAO_TECNICA; 11 titulares, sem repetição, só atletas ativos, partida do time do clube).
- Escalar suspenso, lesionado ou pendurado é permitido: a tela avisa na hora, a decisão é da comissão.
- Decisão em aberto: limite de reservas em `gf.tatica.maximo-reservas` (`TATICA_MAXIMO_RESERVAS`), padrão provisório 12. Confirmar com o regulamento de cada competição.
- Tela `/tatica` (menu "Tática" e botão "Escalação" no detalhe da partida). Arrastar com o CDK do Angular, ou tocar no atleta e depois na vaga (celular e teclado). O anel de fadiga aparece como "não calculado".
- Testes: `EscalacaoTest`, `FormacoesEmArquivoTest`, `EscalacaoIT`, matriz de perfis, specs do front (`escalacao.spec`, `tatica.spec`) e Playwright em `frontend/e2e/escalacao.spec.ts` (desktop e celular). `./mvnw verify`, `npm run verify` e `npm run e2e` passando.
- Pendente: só a execução no CI (job `e2e` novo em `.github/workflows/ci.yml`).

## Testes

- Unitários do serviço de escalação (11 titulares, sem atleta repetido, só atletas ativos do clube).
- Integração: salvar, reabrir e comparar escalações; permissões.
- Teste de ponta a ponta com Playwright: montar escalação com um pendurado e confirmar o aviso.

## Definição de pronto

Critérios marcados e a formação nova adicionada só por configuração, comprovando o item de escopo.
