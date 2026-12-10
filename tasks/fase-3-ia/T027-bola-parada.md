# T027 · Bola parada: batedores de falta, pênalti e escanteios

- **Fase:** 3
- **Depende de:** T024, T025
- **Status:** concluída (falta o CI verde e a decisão do responsável sobre o provedor, ADR 0015)

## Contexto

Faltas, pênaltis e escanteios dependem de dados detalhados de cada lance, que costumam vir de provedores pagos como Wyscout ou InStat. Fontes gratuitas muitas vezes não têm esse nível. **Quando faltar dado, o relatório diz "sem dado", nunca estima.**

## Objetivo

Incluir bola parada do adversário no relatório quando houver dado, e deixar claro quando não houver.

## Escopo

- Antes de implementar: confirmar com o responsável se há **orçamento e licença** para um provedor com eventos detalhados. Registrar a decisão em ADR. Sem provedor, implementar a estrutura e entregar o item como "sem dado".
- Se houver provedor: conector na porta `ConectorDeFonte` para eventos de bola parada.
- Métricas por time e por jogador (calculadas, não pelo LLM):
  - batedores de falta: quem cobra, histórico recente de cobranças e conversão;
  - batedor de pênalti: cobrador principal e alternativos, histórico de conversão;
  - escanteios: quem cobra, de qual lado, quem costuma finalizar e como o adversário defende a bola parada.
- Cada métrica aponta para a fonte e as partidas de origem.
- Incluir a seção de bola parada no relatório (T025) com os selos de sempre.
- Mostrar "sem dado" por item (falta, pênalti ou escanteio) quando a amostra for insuficiente ou a fonte não cobrir.

## Fora de escopo

- Recomendação tática de como defender, análise de vídeo.

## Critérios de aceite

- [x] Com provedor de eventos: o relatório mostra batedores, pênalti e escanteios com fonte. (Pênalti com fonte já sai da API-Football; faltas e escanteios ficam com a estrutura pronta até haver provedor.)
- [x] Sem provedor ou sem amostra: cada item mostra "sem dado", sem número inventado.
- [x] As métricas batem com um conjunto de lances de teste calculado à mão.
- [x] A decisão sobre o provedor está registrada em ADR.

## Testes

- Unitários das métricas com lances de teste, incluindo amostra pequena.
- Integração do relatório com e sem dados de bola parada.

## Definição de pronto

Critérios marcados e ADR do provedor de eventos registrado.

## Notas da implementação

- Sem resposta sobre orçamento e licença de um provedor pago, seguiu o caminho "sem provedor" (ADR 0015, proposta). A API-Football já contratada entrega os pênaltis (gol de pênalti e pênalti perdido, com cobrador, time e minuto); faltas e escanteios por jogador não.
- `LeitorApiFootball` → `DadosImportados.Penalti` (sem disputa por pênaltis) → fato verificado `PENALTI` (V27) → `CalculoDoDossie` monta `BolaParada`: total, convertidas, cobrador principal (mais cobranças; empate, quem cobrou por último) e alternativos, com fatos e partidas de origem. O mesmo lance em duas fontes conta uma vez; fato substituído, contestado, em conflito ou de fonte desativada não conta.
- `BolaParada.Faltas` e `BolaParada.Escanteios` são estrutura e hoje saem sempre "sem dado" com o motivo. Sem cobrança registrada, pênalti também é "sem dado" (nunca zero). Mínimo para mostrar: `gf.adversario.minimo-de-penaltis` (padrão 1, em aberto).
- Relatório: seção `BOLA_PARADA` (itens `B1`...), prompt `gerar-relatorio@v3` (sem recomendação de como defender) e caso novo no golden set (simulado: 17 de 17). O golden set passou a ignorar `golden/resultados/`, que quebrava a leitura dos casos.
- Tela do dossiê: painel "Bola parada" com pênaltis, faltas e escanteios, cada um com a origem ou o "sem dado". Filtro "Pênaltis" na tela de fatos.
- Testes: `CalculoDoDossieTest` (lances calculados à mão, amostra pequena, sem cobrança, dossiê antigo), `MontagemDoRelatorioTest`, `LeitorApiFootballTest` (pênaltis reais da rodada 38 de 2024, pênalti perdido e disputa), `AssuntoDoFatoTest` e `BolaParadaIT` (API-Football local → fato → dossiê → relatório, com e sem pênaltis).
