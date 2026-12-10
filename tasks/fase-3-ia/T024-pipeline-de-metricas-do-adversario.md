# T024 · Pipeline de métricas do adversário

- **Fase:** 3
- **Depende de:** T015, T023
- **Status:** concluída (falta o CI verde)

## Contexto

Os números do relatório são calculados por código, nunca pelo LLM. O LLM só interpreta e redige em cima desses números.

## Objetivo

Calcular, de forma determinística, as métricas do adversário a partir dos dados do banco.

## Escopo

- Métricas do time adversário: forma recente (últimos jogos), desempenho como mandante e visitante, gols pró e contra, formação mais usada e variações, jogadores mais utilizados.
- Métricas por jogador adversário, apenas com os dados que as fontes entregam: minutos, participações em gol, cartões, status (lesionado, suspenso, pendurado) e forma recente.
- Cada métrica guarda de quais fatos e partidas foi calculada, para rastrear até a fonte.
- Quando faltar dado, a métrica retorna "sem dado" e não é estimada.
- Resultado consolidado em um objeto estruturado e versionado ("dossiê do adversário") que alimenta o relatório.
- Implementar no backend, no módulo de adversário, com testes de domínio. O serviço de IA recebe o dossiê pronto.

## Fora de escopo

- Bola parada (T027), escrita do relatório (T025).

## Critérios de aceite

- [x] O dossiê de um adversário é gerado a partir de partidas e fatos existentes.
- [x] Toda métrica aponta para os dados de origem.
- [x] Dado ausente aparece como "sem dado".
- [x] Os números batem com um conjunto de partidas de teste calculado à mão.
- [x] O dossiê é versionado: gerar de novo cria nova versão, sem apagar a anterior.

## Testes

- Unitários com partidas de teste: forma, mandante e visitante, formação mais usada, jogador com poucos dados.
- Integração: dossiê de um adversário real do banco de teste.

## Definição de pronto

Critérios marcados e estrutura do dossiê documentada em `docs/04-ia-adversario.md`.

## Notas da implementação

- Módulo `adversario` no back-end: domínio puro `CalculoDoDossie` (forma, desempenho geral e por mando, formações citadas e situação dos jogadores), gravação versionada em `dossie_adversario` (V24) e API em `/api/v1/partidas/{id}/dossies` e `/api/v1/dossies/{id}` (GESTOR, COMISSAO_TECNICA e ANALISTA). Estrutura documentada em `docs/04-ia-adversario.md`.
- Tela em `/calendario/partidas/:id/adversario` (botão "Adversário" na partida do clube): versão escolhida, gerar nova versão, origem de cada métrica e "sem dado" com o motivo.
- Testes: `CalculoDoDossieTest` (seis jogos calculados à mão, formação, jogador com poucos dados, determinismo) e `DossieDoAdversarioIT` (partidas e fatos de feed reais do banco de teste, origens, versões, perfis e isolamento).
- Premissa em aberto: forma recente = últimos 5 jogos (`gf.adversario.jogos-na-forma`), a confirmar com a comissão técnica.
- Limite das fontes atuais: minutos, participações em gol, cartões e forma individual do adversário, jogadores mais utilizados e "pendurado" saem como "sem dado", porque nenhuma fonte do clube entrega hoje esses números por jogador do adversário. Entram quando a importação passar a gravar escalações e eventos do adversário.
