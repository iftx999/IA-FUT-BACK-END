# T026 · Relatório automático após cada jogo

- **Fase:** 3
- **Depende de:** T012, T015, T025, T018
- **Status:** concluída (falta o CI verde)

## Contexto

Quando um jogo termina, a IA inicia sozinha a análise do próximo confronto e envia o relatório à comissão técnica, sem ninguém pedir. Fluxo completo em `docs/04-ia-adversario.md`.

## Objetivo

Automatizar o ciclo: partida encerrada, coleta, verificação, relatório, envio e atualizações até o jogo.

## Escopo

1. Gatilho: o evento `PartidaEncerrada` (T006 e T015) confirma que a fonte oficial encerrou a partida.
2. Atualizar o seu time: cartões, suspensões, minutos, carga e tabela recalculados.
3. Identificar o próximo adversário pelo calendário. Se ainda não houver próximo jogo, aguardar e reavaliar.
4. Disparar a coleta do adversário nas fontes do catálogo e as verificações (T023).
5. Gerar o relatório (T025).
6. Notificar COMISSAO_TECNICA e GESTOR com resumo e link do relatório completo, pelos canais de cada usuário.
7. Revisões nas coletas seguintes (48 h, 24 h e 2 h antes do jogo): gerar nova versão do relatório e avisar o que mudou (por exemplo, escalação provável alterada).
- Um relatório por partida e por versão, com comparação entre versões ("o que mudou").
- Idempotência: o mesmo `PartidaEncerrada` nunca gera dois relatórios iniciais.
- Falha em qualquer etapa gera alerta ao ANALISTA e não bloqueia as demais.
- Novo alerta "Relatório pronto" (e "Relatório atualizado") na tabela de alertas, prioridade informativa.

## Fora de escopo

- Itens de bola parada se a fonte não tiver dado (T027), WhatsApp (T031).

## Critérios de aceite

- [x] Encerrar uma partida de teste dispara sozinho todo o ciclo até a notificação.
- [x] O mesmo evento duplicado não gera relatório duplicado.
- [x] As revisões geram nova versão e a notificação lista o que mudou.
- [x] Falha na coleta de uma fonte não impede o relatório com as demais.
- [x] Sem próximo jogo cadastrado, o sistema aguarda e avisa o ANALISTA.

## Testes

- Integração ponta a ponta com fonte simulada: da partida encerrada à notificação.
- Idempotência, falha parcial e revisão com mudança de escalação.

## Definição de pronto

Critérios marcados e o ciclo completo demonstrado com uma partida real de teste.

## Notas da implementação

- `RelatorioAutomaticoServico` (módulo `adversario`): o `PartidaEncerrada` de jogo do clube abre uma execução em `relatorio_automatico` (V26) na transação do encerramento, com chave única por clube, partida encerrada e marco. O agendador (`gf.adversario.automatico.*`) leva as execuções adiante: próximo jogo (`ProximoConfronto`), coleta em cada fonte ativa, extração, relatório (T025) e aviso. Depois vêm as revisões de 48 h, 24 h e 2 h, com "o que mudou" (`MudancasNoRelatorio`, pelos itens e não pelo texto do LLM).
- Alertas novos: `RELATORIO_PRONTO`, `RELATORIO_ATUALIZADO` (comissão e gestor, informativo) e `RELATORIO_AUTOMATICO` (analista: sem próximo jogo, falha, desistência). A notificação ganhou `link`, que o sino, a lista e o e-mail usam.
- Importação de temporada: só a última partida encerrada segue; as anteriores são descartadas. A chave estrangeira da partida encerrada é conferida no commit, porque a importação cria a partida já encerrada.
- Os passos 2 e 3 do escopo não precisaram de código novo: cartões, suspensões, minutos, carga e tabela já são calculados na consulta, e a fadiga já é reavaliada quando minutos e carga são lançados.
- Testes: `ProximoConfrontoTest`, `RevisoesTest`, `MudancasNoRelatorioTest` e `RelatorioAutomaticoIT` (ponta a ponta com fontes RSS locais, idempotência, revisão com mudança de escalação, fonte fora do ar, sem próximo jogo, IA fora do ar).
- Demonstração em 09/12/2026 no ambiente local (Clube Local): o encerramento de um jogo de teste gerou sozinho, em cerca de 1 minuto, o relatório do jogo seguinte (Grêmio), a notificação no painel e o e-mail. Prints em `prints/T026-relatorio-automatico/`.
- Nos testes, o conector `rss` ganhou o mesmo limite alto do conector `teste`. As coletas desta tarefa esgotavam o limite de produção (30 por minuto) e travavam outras classes de teste.
- Em aberto (README): revisões e esperas são premissas operacionais. Revisão sem mudança não avisa. O link do aviso abre a página do adversário até a T028 criar a tela do relatório.
