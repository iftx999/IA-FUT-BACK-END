# ADR 0015 · Provedor de eventos para bola parada

- **Data:** 2026-12-09
- **Status:** proposta (falta o responsável confirmar se há orçamento e licença para um provedor pago)

## Contexto

A T027 quer a bola parada do adversário no relatório: batedores de falta, batedor de pênalti e escanteios (quem cobra, de que lado, quem finaliza, como o adversário defende). Esse nível de detalhe, lance a lance, costuma vir de provedores pagos de eventos (Wyscout, InStat, Opta/Stats Perform, StatsBomb), com contrato e licença próprios. A regra do projeto vale aqui também: o que a fonte não entrega sai como "sem dado", nunca estimado.

A tarefa pede confirmar orçamento e licença antes de implementar. Não houve resposta até esta data. Por isso a implementação segue o caminho "sem provedor", e a decisão do responsável fica em aberto.

O que a fonte já contratada entrega: a API-Football (ADR 0011) traz, nos detalhes de cada jogo, os eventos de gol, entre eles o gol de pênalti (`Goal / Penalty`) e o pênalti perdido (`Goal / Missed Penalty`), com cobrador, time e minuto. Ela **não** traz cobranças de falta, nem quem cobrou ou quem finalizou o escanteio. No nível do jogo, há só o total de escanteios do time, que não responde ao que a tarefa pede.

## Opções consideradas

1. **Contratar um provedor de eventos detalhados agora.** Cobre faltas e escanteios, mas depende de orçamento, contrato e licença que ninguém confirmou.
2. **Sem provedor novo, usando o que a API-Football já entrega.** O pênalti sai com dado real. Faltas e escanteios saem como "sem dado", e a estrutura fica pronta para um provedor futuro.
3. **Inferir bola parada de texto de imprensa (LLM).** Barato, mas a amostra fica irregular e sem garantia. O resultado seria pouco mais que estimativa, o que contraria a regra do relatório.

## Decisão

Opção 2, até o responsável decidir sobre o provedor.

- O `LeitorApiFootball` lê os pênaltis cobrados no jogo (sem a disputa por pênaltis) para o formato padrão (`DadosImportados.Penalti`). A importação grava cada cobrança como fato verificado `PENALTI`, com cobrador, time, minuto e resultado, ligado à partida. Na verificação cruzada, o assunto é o lance: partida, time e minuto.
- O `CalculoDoDossie` conta as cobranças do adversário nas partidas que entraram no dossiê: total, convertidas, cobrador principal e alternativos, cada um com os fatos e as partidas de origem. Abaixo de `gf.adversario.minimo-de-penaltis` (padrão 1, em aberto), o item sai como "sem dado".
- `BolaParada.Faltas` e `BolaParada.Escanteios` ficam como estrutura. Hoje sempre saem "sem dado", com o motivo: precisa de provedor de eventos detalhados.
- Um provedor futuro entra como mais um `ConectorDeFonte` e um `LeitorDeDados` que preencham o formato padrão. O cálculo de faltas e escanteios entra no `CalculoDoDossie`, com teste de lances calculados à mão, como o de pênaltis.

## Consequências

- O histórico de pênaltis cresce rodada a rodada, porque o conector traz os detalhes só da rodada do jogo do clube. A importação da temporada inteira de uma vez não traz os pênaltis das rodadas anteriores.
- O selo do pênalti segue a regra de sempre (ADR 0014): vindo só da API esportiva, sai como **não confirmado**.
- Jogo cujo time não foi ligado pelo analista não entra no calendário, e o pênalti dele também não.
- **Em aberto:** orçamento e licença de um provedor de eventos detalhados, e o mínimo de cobranças para mostrar os batedores.
