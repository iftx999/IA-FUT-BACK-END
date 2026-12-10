# T006 · Competições, partidas e calendário

- **Fase:** 1
- **Depende de:** T003
- **Status:** em andamento

## Contexto

O calendário organiza jogos, rodadas e competições. Na fase 1 os dados são lançados manualmente. A coleta automática entra na fase 2.

## Objetivo

Cadastrar competições e partidas, lançar resultados e consultar o calendário do clube.

## Escopo

- Entidades Competição (nome, série, temporada, tipo: pontos corridos ou mata-mata), Rodada e Partida (data, rodada, mandante, visitante, placar, situação: AGENDADA, EM_ANDAMENTO, ENCERRADA, ADIADA).
- Cadastro de Times adversários (global): nome e sigla. Sem escudo de adversário.
- Validar o desenho Time global + Clube (ver `docs/02-modelo-de-dados.md`). Se mudar, registrar um ADR.
- API e tela para criar competição, gerar ou lançar partidas e editar resultado.
- Ao registrar uma partida como ENCERRADA, publicar um evento de domínio interno `PartidaEncerrada` (em memória, sem fila). A fase 3 usará esse evento para disparar o relatório automático.
- Tela de calendário do clube: próximos jogos e jogos passados, com filtro por competição.
- Edição de placar e situação restrita a GESTOR e COMISSAO_TECNICA.

## Fora de escopo

- Importação automática de resultados, tabela de classificação (T011), viagens e treinos no calendário.

## Critérios de aceite

- [x] Criar competição, times e partidas funciona e respeita o isolamento por clube.
- [x] Mudar a situação de uma partida para ENCERRADA publica `PartidaEncerrada` uma única vez.
- [x] Calendário mostra o próximo jogo do clube em destaque.
- [x] Perfis sem permissão não editam resultado.
- [x] Não é possível lançar partida com mandante igual a visitante.

## Notas de implementação

- Desenho validado e registrado no ADR 0005: `Time` global, imutável pela API, nome único sem acento; carga inicial (migração V5) com os 40 times da Série A e B de 2026, escolhidos numa lista com busca no lançamento da partida e no provisionamento do clube (`ProvisionamentoDeClube.provisionar(timeId, ...)`).
- Permissões (confirmadas pelo responsável do produto em 2026-12-07): todos os perfis leem calendário, competições e times; GESTOR e COMISSAO_TECNICA cadastram competições, times e partidas e registram resultados.
- "Gerar partidas" ficou como lançamento manual, uma a uma (confirmado). A rodada é criada no primeiro lançamento com aquele número.
- API: `/api/v1/times` (busca e cadastro), `/api/v1/competicoes` (CRUD sem exclusão), `/api/v1/partidas` (lista com `periodo` PROXIMAS/PASSADAS/TODAS, `competicaoId` e `apenasDoClube`, lançamento, edição e `PUT /{id}/resultado`). A competição de uma partida não muda depois do lançamento.
- `PartidaEncerrada` sai uma única vez por partida (flag `encerramento_publicado`), inclusive se o placar for corrigido ou a partida reaberta. Ouvinte provisório só registra em log após o commit; a fase 3 o substitui.
- Datas: a API trafega instantes em UTC; a tela mostra e recebe no horário de Brasília (`features/calendario/datas.ts`).
- Front: menu Calendário para todos os perfis; destaque do próximo jogo (ignora adiados), abas Próximos/Resultados com Vitória/Empate/Derrota, filtro por competição, tela de partida com placar por contadores e tela de competições. Conferido em 1440px e 390px.
- Pendente: execução no CI (o repositório ainda não tem remoto).

## Testes

- Unitários das regras de partida e do evento de domínio.
- Integração: criação, edição de resultado, filtros e permissões.

## Definição de pronto

Critérios marcados e OpenAPI atualizado.
