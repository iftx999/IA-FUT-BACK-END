# T029 · Escalação provável do adversário no campo tático

- **Fase:** 4
- **Depende de:** gate da fase 3, T009, T023
- **Status:** concluída (falta o CI verde)

## Contexto

O campo tático mostra a escalação do seu time. Agora ele também mostra a escalação provável do adversário, com a confiança de cada nome.

## Objetivo

Alternar o campo entre o seu time e o adversário, com selo de confiança por atleta.

## Escopo

- Botão para alternar entre "meu time" e "adversário" no campo tático.
- Escalação provável do adversário montada a partir de fatos verificados e do histórico de uso (T024). Formação mais usada como padrão, ajustada pela informação mais recente.
- Cada atleta do adversário mostra selo de confiança (confirmado oficial, imprensa, não confirmado), cartões acumulados e status (lesionado, suspenso, pendurado). Sem detalhe clínico.
- Reservas prováveis no banco.
- Quando a escalação provável mudar, alerta "Escalação" para a COMISSAO_TECNICA (tabela de alertas do documento de notificações).
- Anel de fadiga **não** é exibido para adversários (não há dado de carga). Mostrar "sem dado".
- Comparar a escalação provável com a anterior do adversário.

## Fora de escopo

- Posicionamento livre e setas (T034), sugestão automática de ajuste (T030).

## Critérios de aceite

- [x] O campo alterna entre os dois times sem recarregar a tela.
- [x] Cada atleta do adversário mostra o selo de confiança correto.
- [x] Mudança na escalação provável gera alerta uma única vez.
- [x] Sem dado de escalação, o campo mostra "sem dado" em vez de montar um time por palpite.

## Testes

- Unitários da montagem da escalação provável com fatos de diferentes confianças.
- Ponta a ponta (Playwright): alternar, ver selos e receber o alerta de mudança.

## Definição de pronto

Critérios marcados e telas verificadas no celular.

## Notas da implementação

Detalhes e regras em `docs/04-ia-adversario.md` ("Escalação provável no campo").

- A escalação **usada** em cada jogo (formação, 11 titulares com posição e grade, banco) já vinha nos detalhes da API-Football: o `LeitorApiFootball` passou a ler e cada uma vira fato `ESCALACAO` (V29). Com isso o dossiê preenche "mais utilizados" e o relatório ganha "Mais escalados como titulares".
- `CalculoDaEscalacaoProvavel` (domínio puro) escolhe os 11 nesta ordem: escalação publicada do próprio jogo; provável completa (11 nomes) informada por uma fonte depois do último jogo, a oficial primeiro; última escalação na formação mais usada. Quem está lesionado ou suspenso sai, e entra quem mais foi titular na posição; sem ninguém, a vaga fica em aberto. Sem nada, "sem dado".
- Selo do jogador: o mais forte entre as fontes que o apontam **para este jogo**. Só pelo histórico, é sempre "não confirmado".
- Cartões do adversário pelas regras da competição (`CalculadoraDisciplinar`), só quando as fontes cobriram todos os jogos dele; senão, "sem dado" com a contagem da cobertura.
- `GET /partidas/{id}/escalacao-provavel` calcula na consulta. Lê quem lê o relatório (regra do clube, T028).
- `MonitorDaEscalacaoProvavel` (a cada 5 min) compara a do próximo jogo com a última que viu (`escalacao_provavel_vista`) e publica `EscalacaoProvavelAlterada`: alerta "Escalação" para a comissão, uma vez por mudança, só com nomes e formação, com link para `/tatica?partida=...&lado=adversario`.
- Tela: botão "Meu time / Adversário" no campo. Trocar não recarrega e não perde a edição em andamento.
- **Premissas, ajustáveis:** histórico de 5 escalações (`ADVERSARIO_ESCALACAO_JOGOS_DE_HISTORICO`) e monitor a cada 5 min (`ADVERSARIO_ESCALACAO_MONITOR_INTERVALO`).
- **Fora desta tarefa:** a outra metade do alerta da tabela de notificações ("sua escalação perde um atleta") não estava no escopo e segue por fazer.
- Testes: `CalculoDaEscalacaoProvavelTest`, `LeituraDeEscalacaoTest`, `LeitorApiFootballTest`, `EscalacaoProvavelIT` (API-Football local → fato → provável → notícia de lesão → alerta único), `escalacao-do-adversario.spec`, `tatica.spec` e o ponta a ponta `e2e/escalacao-do-adversario.spec.ts` (desktop e celular), com uma API-Football de mentira (`e2e/api-football-local.mjs`).
- O relatório do adversário (T025) passou a usar a mesma conta de cartões e as formações usadas nos jogos: antes, dizia "sem dado" para o que o campo já mostrava.
