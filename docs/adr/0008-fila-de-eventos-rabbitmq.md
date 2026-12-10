# ADR 0008 · Fila de eventos: RabbitMQ

- **Data:** 2026-12-08
- **Status:** aceita

## Contexto

A T012 pede uma fila de eventos para a ingestão: cada coleta publica `ColetaConcluida`, consumidores idempotentes, fila de mensagens mortas e falhas de conector que não derrubam as outras fontes. Critérios: simplicidade de operação, volume esperado e familiaridade do time.

Volume esperado: dezenas de fontes por clube, três a cinco coletas por jogo, 40 clubes no máximo. São milhares de mensagens por semana, não por segundo. Não há necessidade de reler o histórico pela fila: o dado bruto já fica no PostgreSQL.

## Opções consideradas

1. **Kafka.** Log durável e releitura de eventos, ótimo para alto volume. Custa mais para operar (KRaft, partições, retenção), e fila de mensagens mortas e novas tentativas precisam ser montadas à mão. Exagero para o volume.
2. **RabbitMQ.** Um contêiner, painel web pronto, dead-letter exchange nativa, confirmação de publicação, integração madura no Spring (Spring AMQP) e no Python (fase 3, `aio-pika`). Não guarda histórico depois do consumo, o que não faz falta aqui.

## Decisão

RabbitMQ 4 (`rabbitmq:4.1-management-alpine` no `docker-compose` e nos testes com Testcontainers).

- Exchange de tópicos `gf.ingestao`. `coleta.concluida` vai para `gf.ingestao.coletas`; `coleta.falhou` vai para a fila de falhas `gf.ingestao.falhas` (alerta de falha de coleta, T018).
- Toda fila de consumo tem dead-letter: depois das novas tentativas do consumidor (`spring.rabbitmq.listener.simple.retry`), a mensagem vai, pela exchange `gf.ingestao.mortas`, para `<fila>.dlq`.
- O tipo da mensagem vai no cabeçalho `__TypeId__` por nome estável (`coleta.concluida`, `coleta.falhou`), não pelo nome da classe Java, para o serviço de IA em Python ler as mesmas mensagens. Só esses tipos são aceitos na leitura.
- **Saída pelo banco (outbox simplificado).** A coleta é gravada antes de publicar. O publicador espera a confirmação do broker e só então grava `coleta_bruta.evento_publicado_em`. O agendador republica o que ficou sem confirmação (`gf.ingestao.republicar-apos`). Entrega é pelo menos uma vez.
- **Consumidores idempotentes.** O id do evento é o id da coleta. Cada `ProcessadorDeColeta` grava `(consumidor, evento_id)` em `evento_processado` na mesma transação do seu trabalho; evento repetido é pulado.
- **Agendamento** com Spring Scheduler (sem Quartz): a cada `gf.ingestao.intervalo`, o ciclo calcula as janelas devidas a partir dos horários de cada fonte (`fonte_dados.antecedencias_min`) e reserva cada janela com `UNIQUE (fonte, partida, antecedência)`, então várias instâncias não coletam duas vezes. Quartz fica para quando houver agendamentos que não caibam nesse modelo.

## Consequências

- Mais um serviço no ambiente local e no deploy (RabbitMQ). Credenciais por `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER` e `RABBITMQ_PASSWORD`.
- Com o broker fora, a coleta continua gravando o dado bruto; os eventos saem quando ele voltar. O health check da aplicação fica `DOWN` enquanto o broker estiver fora.
- Uma coleta interrompida no meio (processo derrubado) fica `EM_ANDAMENTO` e a janela não roda de novo. O painel de saúde das fontes (T019) deve mostrar esses casos.
- Os alertas da fase 1 (ADR 0007) continuam síncronos. Passar `SituacaoDisciplinarAlterada` e `LesaoAlterada` pela fila fica para a T018, se for preciso.
