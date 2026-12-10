# T018 · Alertas de fadiga e de falha de coleta, e alertas por evento

- **Fase:** 2
- **Depende de:** T012, T017, T010
- **Status:** em andamento (falta o CI verde)

## Contexto

Os alertas da fase 1 rodam de forma síncrona. Com a fila de eventos (T012), o motor passa a reagir a eventos. Entram os alertas de fadiga e de falha de coleta.

## Objetivo

Mover o motor de alertas para eventos e acrescentar os alertas de fadiga e de coleta.

## Escopo

- Trocar a chamada síncrona do motor de alertas por consumo de eventos (`CartaoRegistrado`, `LesaoAlterada`, `FadigaAlterada`, `ColetaFalhou`). Seguir o ponto de extensão da T010.
- Novos alertas:

| Alerta | Gatilho | Destinatários | Prioridade |
|---|---|---|---|
| Fadiga | Nível de fadiga muda para alta (ou média, se configurado) | PREPARACAO_FISICA, COMISSAO_TECNICA | Atenção ou crítico |
| Falha de coleta | Fonte fora do ar ou erro repetido | ANALISTA | Atenção |
| Fontes em conflito | Dado divergente entre fontes ou com a tabela oficial | ANALISTA | Atenção |

- Alerta de fadiga mostra o motivo da regra.
- Deduplicação e agrupamento seguem a T010. Se necessário, usar Redis para a deduplicação e registrar em ADR.
- Garantir que nenhum alerta antigo se perca na migração (reprocessar pendentes).

## Fora de escopo

- WhatsApp e push (T031), relatório pronto (T026).

## Critérios de aceite

- [x] Os alertas da fase 1 continuam funcionando, agora por evento.
- [x] Atleta que passa a fadiga alta gera alerta com o motivo, uma vez.
- [x] Fonte com falhas repetidas gera um único alerta de falha de coleta.
- [x] Reprocessar um evento não duplica alertas.

## Testes

- Integração com o broker: publicação, consumo, idempotência e deduplicação.
- Unitários das regras de alerta novas.

## Definição de pronto

Critérios marcados e ADR da deduplicação (Redis ou banco) registrado.

## Notas da implementação

- **ADR e documentação:** ADR 0010, com deduplicação no banco e sem Redis. Detalhes em `docs/05-notificacoes.md` e `docs/10-fadiga.md`.
- **Caixa de saída:** `evento_saida` com a `CaixaDeSaida` (compartilhado). Os eventos saem na exchange `gf.eventos` e os alertas leem `gf.alertas.eventos`, `gf.ingestao.falhas` e `gf.ingestao.conflitos`. O `ReceptorDeEventos` substitui o `OuvinteDeFatos` síncrono.
- **Eventos:**

  | Evento da tarefa | Nome usado |
  |---|---|
  | `CartaoRegistrado` | `disciplina.situacao-alterada` (a classe `SituacaoDisciplinarAlterada`) |
  | `LesaoAlterada` | `medico.lesao-alterada` |
  | `FadigaAlterada` | `fadiga.nivel-alterado` |
  | `ColetaFalhou` | `coleta.falhou` |
  | — | `coleta.conflito` (`ConflitoDeFontes`, novo) |

- **Fadiga:** o `MonitorDeFadiga` reavalia e publica só quando o nível muda. O estado fica em `fadiga_atleta`.
- **Premissas configuráveis:**
  - Alerta de fadiga a partir de alta (`gf.alertas.fadiga.nivel-minimo`), com prioridade "atenção". O gestor pode mudar para crítico.
  - Falha de coleta a partir de 1 coleta falha (`gf.alertas.coleta.falhas-seguidas`), porque cada coleta já esgotou as novas tentativas.
  - Reavaliação periódica a cada 1 h (`gf.fadiga.monitor.intervalo`).
- **Fontes em conflito:** o contrato do evento e o alerta estão prontos. Quem detecta a divergência é a verificação dos dados coletados, que ainda não existe (fonte inicial da T013).
- **Testes:**
  - `AlertasPorEventoIT`, com broker real: fadiga, gatilho por lançamento de minutos, reentrega, republicação de pendente, falha de coleta e conflito.
  - Unitários: `GatilhoDeFadigaTest` e `FatosDaFase2Test`.
  - `AlertasIT` passou a esperar a fila.
