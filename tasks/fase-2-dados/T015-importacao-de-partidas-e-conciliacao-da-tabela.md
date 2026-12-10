# T015 · Importação automática de partidas e conciliação da tabela

- **Fase:** 2
- **Depende de:** T013, T014, T011
- **Status:** em andamento (falta o CI verde; os dados reais dependem do provedor da ADR 0011)

## Contexto

Na fase 1 os resultados eram lançados à mão e a tabela era calculada. Agora os resultados chegam da fonte, e a tabela calculada passa a ser comparada com a tabela oficial.

## Objetivo

Atualizar calendário e resultados automaticamente e detectar divergência entre a classificação calculada e a oficial.

## Escopo

- Importação periódica de partidas, placares e situação (agendada, encerrada, adiada).
- Quando a partida passa a ENCERRADA por importação, publicar `PartidaEncerrada` (mesmo evento da T006).
- Edição manual de resultado continua possível, mas fica marcada como "lançamento manual" e é sobrescrita ou sinalizada quando a fonte oficial divergir.
- Importar a classificação oficial e comparar com a calculada. Divergência gera um alerta de conflito de fontes para o ANALISTA, com o detalhe da diferença.
- Zonas e critérios de desempate seguem a configuração por competição (T011).

## Fora de escopo

- Cenários de classificação (T033), outras competições fora das cadastradas.

## Critérios de aceite

- [x] Resultados novos entram sem intervenção e o calendário atualiza sozinho.
- [x] `PartidaEncerrada` é publicado uma única vez por partida.
- [x] Divergência entre tabela calculada e oficial gera alerta com as posições e pontos diferentes.
- [x] Lançamento manual aparece marcado e não passa por oficial.

## Testes

- Integração com respostas gravadas da fonte: rodada completa, adiamento, correção de placar.
- Unitários da comparação de classificações.

## Definição de pronto

Critérios marcados e evento `PartidaEncerrada` verificado de ponta a ponta.

## Notas da implementação (2026-12-08)

- **Coleta depois do jogo.** O horário de coleta da fonte aceita valor negativo, até 7 dias depois do início (ex.: `-180` = 3 h depois), para buscar o resultado.
  - Antes do início, valem só as janelas de antes, e só para partida agendada.
  - Depois do início, valem só as de depois, e nunca para partida adiada.
  - A consulta passou a trazer só os jogos do time do clube. Antes, um confronto entre outros times gravado pela importação também abriria janelas de coleta.
- **Resultado importado.** Entra pelo `PartidaServico.registrarResultadoImportado`. Correção de placar atualiza o calendário. `PartidaEncerrada` continua único (domínio `Partida`); o IT confere com um ouvinte de teste.
- **Lançamento manual.**
  - `partida.resultado_manual` marca o resultado lançado à mão. A API devolve `resultadoManual`; a tela mostra "Lançamento manual" no lugar do selo de origem, e o calendário mostra "lançamento manual".
  - A fonte só mexe nele quando traz resultado final (encerrada ou adiada). Se for igual, o resultado passa a valer como importado. Se for diferente, segue `gf.importacao.resultado-manual`:
    - `SINALIZAR`, o padrão: mantém o lançamento e publica `ConflitoDeFontes` ("Lançamento manual" × fonte), que vira alerta e item de revisão;
    - `SOBRESCREVER`: aplica o resultado da fonte.
- **Classificação oficial.**
  - O formato padrão ganhou `classificacao` (opcional): time, posição, pontos e jogos.
  - A comparação com a tabela calculada fica no domínio puro `ConferenciaDaTabela`. Diverge o time com posição ou pontos diferentes, ou que só aparece numa das tabelas.
  - `ConferenciaDaTabelaServico` grava a divergência em `divergencia_tabela`, uma aberta por competição e fonte, e publica `TabelaDivergente`, que vira alerta "Fontes em conflito" para o ANALISTA, com posições e pontos.
  - A mesma divergência numa coleta seguinte não repete o alerta. Uma diferente substitui a anterior. Tabelas iguais encerram a aberta.
  - Time da classificação ainda sem ligação adia a conferência; o nome vai para a revisão.
- **`ConflitoDeFontes`.** Passou a ser `EventoDeIntegracao`, publicado pela caixa de saída. As duas filas de conflito também ouvem `gf.eventos`.
- **Endpoint.** `GET /divergencias-de-tabela` (ANALISTA e GESTOR). No painel de fontes (T019), aba "Tabela" em "Para revisar".
- Testes:
  - unitários: `ConferenciaDaTabelaTest`, `PlanoDeColetasTest`, `FonteDadosTest`, `PartidaTest`, `DadosImportadosTest`, `FatosDaFase2Test`;
  - integração: `ImportacaoDePartidasIT`, com respostas gravadas (`importacao/rodada-depois-do-jogo.json`):
    - rodada completa, correção de placar e adiamento com nova data;
    - lançamento manual com divergência e depois confirmado;
    - tabela divergente alertada uma vez e depois encerrada;
    - perfis;
  - front: `saude-das-fontes.spec`, `partida-detalhe.spec`, `rotulos.spec`.
- Decisões assumidas (configuráveis; validar com o clube):
  - Resultado manual diferente da fonte é **sinalizado**, não sobrescrito. A troca é `IMPORTACAO_RESULTADO_MANUAL=SOBRESCREVER`.
  - Qualquer fonte cadastrada pode trazer resultado e classificação. A confiança dela aparece pelo selo (T014). Restringir a conferência à fonte `OFICIAL` é uma mudança pequena, se o clube preferir.
  - Divergência considera posição e pontos. Os jogos vêm junto só para explicar a diferença.
  - A classificação oficial não vira fato verificado: ela só é comparada, não exibida como dado.
  - Resultados lançados antes da V20 ficam como não manuais, porque não há como distingui-los.

