# T017 · Fadiga por regras configuráveis

- **Fase:** 2
- **Depende de:** T016, T009
- **Status:** em andamento (falta a revisão da sugestão com a preparação física e o CI verde)

## Contexto

O alerta de fadiga começa com **regras transparentes e configuráveis**, e cada aviso mostra o motivo. Um modelo preditivo só entra depois que a comissão confiar nas regras. Os limites padrão serão definidos com a preparação física: **não inventar valores**.

## Objetivo

Calcular o nível de fadiga de cada atleta (baixa, média, alta) por regras, com explicação.

## Escopo

- Motor de regras de fadiga no domínio, em classes puras. Fatores iniciais: minutos acumulados em uma janela, jogos em sequência, intervalo curto entre jogos e carga de treino acima do limite.
- Cada regra tem limites configuráveis por clube (janela, quantidade, nível resultante). Sem valores fixos no código. Valores iniciais vêm de uma configuração padrão editável, marcada como "a validar com a preparação física".
- O resultado traz o nível e o **motivo** em texto (por exemplo, "4 jogos em 11 dias").
- Tela de configuração das regras para PREPARACAO_FISICA e GESTOR.
- Anel de fadiga do campo tático (T009) passa a mostrar o nível calculado. Fadiga alta continua tracejada.
- Ao escalar atleta com fadiga alta, o aviso do campo mostra o motivo.

## Fora de escopo

- Modelo preditivo, integração com GPS, alertas de fadiga (T018).

## Critérios de aceite

- [x] Mudar um limite na configuração muda o nível sem alterar código.
- [x] Todo nível de fadiga exibido tem o motivo legível.
- [x] O campo tático mostra o anel correto para cada atleta.
- [x] Atleta sem dados suficientes mostra "não calculado", não um nível chutado.

## Testes

- Unitários com tabela de casos por regra e combinação de regras.
- Integração: configuração por clube e exibição no campo.

## Definição de pronto

Critérios marcados e a configuração padrão revisada com a preparação física (registrar no ADR).

## Notas da implementação

- 2026-12-08: módulo `fadiga`, migração V15 (`configuracao_fadiga` e `regra_fadiga`, com isolamento por clube) e ADR 0009 (status: proposta). Regras, níveis e telas em `docs/10-fadiga.md`.
- Motor puro (`MotorDeFadiga`) com quatro fatores: minutos jogados, jogos na janela, intervalo curto e carga de treino. O nível é o maior disparado, e as regras desse nível viram os motivos (uma por fator e janela). Com dado faltando, o resultado é `NAO_CALCULADO` ou uma pendência, nunca um chute.
- Entrada: `HistoricoDeCarga` (módulo `carga`) dá os jogos com os minutos, os treinos e as partidas encerradas sem escalação. A porta `PartidasParaMinutos` ganhou `encerradasSemEscalacao`.
- API:
  - `GET /api/v1/fadiga?data=` (todos os perfis);
  - `GET /api/v1/fadiga/regras` (GESTOR, PREPARACAO_FISICA e COMISSAO_TECNICA);
  - `PUT /api/v1/fadiga/regras` (GESTOR e PREPARACAO_FISICA).
- Telas:
  - `/carga/fadiga`: regras, com a frase de cada uma e a contagem do elenco por nível;
  - anel no campo tático, com alta tracejada, e aviso com o motivo ao escalar atleta com fadiga alta;
  - selo de fadiga na tela de carga e painel "Fadiga hoje" na página do atleta.
- Sugestão inicial em `gf.fadiga.sugestao`, ainda não validada:
  - 180 min em 7 dias = média;
  - 270 min em 7 dias = alta;
  - 3 jogos em 7 dias = alta;
  - intervalo menor que 3 dias = média;
  - carga sem limite e inativa, porque a unidade é do clube.
- Premissas (configuráveis):
  - o campo tático avalia na data do jogo, e jogo encerrado mostra a fadiga de hoje;
  - só a fadiga alta gera aviso no campo;
  - a data avaliada fica a no máximo 366 dias de hoje.
- Testes:
  - unitários: `MotorDeFadigaTest` (tabela de casos por regra e combinação) e `RegraDeFadigaTest`;
  - integração: `FadigaIT` (sugestão, mudança de limite, partida sem escalação, permissões e isolamento por clube) e a matriz de perfis;
  - front: specs de `regras-de-fadiga`, campo tático (anel e aviso), carga e página do atleta.
- Pendente: revisar a sugestão com a preparação física e registrar no ADR 0009.
