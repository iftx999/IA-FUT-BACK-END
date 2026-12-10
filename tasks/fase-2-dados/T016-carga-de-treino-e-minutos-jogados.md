# T016 · Carga de treino e minutos jogados

- **Fase:** 2
- **Depende de:** T005, T006
- **Status:** em andamento (falta o CI verde)

## Contexto

A fadiga (T017) depende de minutos jogados, sequência de jogos, intervalo entre partidas e carga de treino. Esta tarefa cria os dados de entrada. A integração com GPS fica para a fase 4.

## Objetivo

Registrar e consultar minutos jogados e carga de treino de cada atleta.

## Escopo

- Entidade CargaTreino: atleta, data, minutos, carga (valor numérico definido pela preparação física) e esforço percebido (escala simples).
- Minutos jogados por partida, derivados da escalação e das substituições. Registrar entrada e saída de cada atleta na partida (minuto).
- Entrada de carga de treino por tela (lançamento por atleta e por grupo) e por importação de planilha CSV com validação linha a linha e relatório de erros.
- Tela da PREPARACAO_FISICA: carga por atleta e por período, minutos acumulados, jogos em sequência e intervalo desde o último jogo.
- Permissão: lançar e ver carga detalhada só PREPARACAO_FISICA e GESTOR. COMISSAO_TECNICA vê o resumo.

## Fora de escopo

- Cálculo de fadiga (T017), integração com GPS (T032).

## Critérios de aceite

- [x] Carga lançada manualmente e por CSV aparece na tela do atleta.
- [x] CSV com linhas inválidas importa as válidas e lista os erros por linha.
- [x] Minutos jogados batem com a escalação e as substituições registradas.
- [x] Permissões por perfil respeitadas e isoladas por clube.

## Testes

- Unitários do cálculo de minutos e de intervalo entre jogos.
- Integração: lançamento, importação de CSV com erros e permissões.

## Definição de pronto

Critérios marcados e modelo de CSV documentado em `docs/`.

## Notas da implementação

- 2026-12-08: módulo `carga`, migração V14 (`carga_treino`, `minutagem_partida`, `substituicao`, todas com isolamento por clube). Regras, permissões e modelo de CSV em `docs/09-carga-de-treino.md`.
- Minutos jogados: calculados na consulta por `Minutagem.calcular` a partir da escalação, das substituições, da duração e dos vermelhos com minuto. Se as substituições ficarem inconsistentes com a escalação, vale só a escalação e a resposta traz `inconsistencia`.
- API:
  - `GET /api/v1/carga/resumo` e `GET /api/v1/atletas/{id}/carga`;
  - `POST /api/v1/cargas` (lançamento em grupo, com valores por atleta);
  - `POST /api/v1/cargas/importacao` (CSV);
  - `DELETE /api/v1/cargas/{id}`;
  - `GET` e `PUT /api/v1/partidas/{id}/minutos`.
- Telas:
  - `/carga`: painel do grupo, lançamento e importação. É a tela inicial da PREPARACAO_FISICA.
  - `/carga/atletas/:id`: gráfico de carga por dia, com os dias de jogo marcados, sessões e jogos.
  - Painel "Minutos jogados" no detalhe da partida.
- Premissas provisórias (configuráveis em `gf.carga.*` ou anotadas no doc):
  - a duração padrão da partida é 90 min;
  - cada partida aceita no máximo 5 substituições (IFAB);
  - o período máximo é de 366 dias;
  - só contam as partidas encerradas com escalação;
  - um vermelho sem minuto não encerra o tempo do atleta;
  - "jogos em sequência" é contado dentro do período consultado;
  - o CSV acha o atleta pelo nome, e reimportar substitui o lançamento anterior;
  - a COMISSAO_TECNICA vê o resumo e registra substituições, mas não lança carga.
- Testes:
  - unitários: `MinutagemTest`, `ResumoDeJogosTest`, `ImportacaoDeCargaTest` e `CargaTreinoTest`;
  - integração: `CargaIT` e a matriz de perfis;
  - front: specs de `carga`, `carga-do-atleta` e `minutos-da-partida`, além de `periodo`.
  - `./mvnw verify` e `npm run verify` passam.
