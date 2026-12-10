# T012 · Ingestão base: fila de eventos, agendador e porta de conector

- **Fase:** 2
- **Depende de:** gate da fase 1 (dados do elenco validados pelo clube)
- **Status:** em andamento (falta o CI verde)

## Contexto

A fase 2 traz dados externos. Antes de qualquer fonte, é preciso a infraestrutura que agenda coletas, guarda o dado bruto e publica eventos. Ver `docs/03-coleta-e-verificacao.md`.

## Objetivo

Infraestrutura de ingestão pronta para receber conectores, com fila de eventos e agendamento.

## Escopo

- Decidir entre Kafka e RabbitMQ e registrar em ADR (critérios: simplicidade de operação, volume esperado, familiaridade do time). Adicionar ao `docker-compose.yml`.
- Porta de conector no domínio: interface `ConectorDeFonte` com `buscar(contexto)` que devolve dados brutos. Cada fonte futura implementa essa porta.
- Entidades FonteDados (nome, tipo, URL, peso de confiança, modo de uso, ativa) e ColetaBruta (fonte, conteúdo bruto, data e hora, status).
- Agendador (Quartz ou Spring Scheduler) com coletas configuráveis por fonte e por horário relativo ao jogo (48 h, 24 h e 2 h antes).
- Cada coleta concluída publica um evento `ColetaConcluida`. Consumidores idempotentes e fila de falhas (dead-letter).
- Cada conector com timeout, nova tentativa com espera crescente e limite de requisições.
- O dado bruto é sempre guardado.

## Fora de escopo

- Qualquer conector real (T013), verificação (T014), uso de LLM.

## Critérios de aceite

- [x] Um conector falso de teste é agendado, executa, grava ColetaBruta e publica o evento.
- [x] Falha repetida de um conector vai para a fila de falhas sem derrubar as outras fontes.
- [x] Reprocessar o mesmo evento não duplica dados.
- [x] Alterar o horário de coleta de uma fonte não exige mudança de código.

## Testes

- Integração com Testcontainers (PostgreSQL e o broker escolhido): agendamento, publicação, consumo idempotente e dead-letter.
- Unitários da política de nova tentativa.

## Definição de pronto

ADR da fila registrado, critérios marcados e CI verde.

## Notas da implementação

- 2026-12-08: RabbitMQ (ADR 0008). Módulo `ingestao`: domínio (`FonteDados`, `ColetaBruta`, `PlanoDeColetas`, `PoliticaDeNovaTentativa`, `LimiteDeRequisicoes`, porta `ConectorDeFonte`, porta `ProcessadorDeColeta` para os consumidores das próximas tarefas), migrações V12 e V13.
- Agendador: Spring Scheduler a cada `gf.ingestao.intervalo`. Os horários de coleta são de cada fonte (`antecedenciasMin`, padrão sugerido 48 h, 24 h e 2 h) e mudam por `PUT /api/v1/fontes/{id}`. Se o sistema ficou parado e perdeu uma janela, roda só a vencida mais perto do jogo.
- Conector: timeout (`gf.ingestao.timeout`), novas tentativas com espera crescente (`gf.ingestao.nova-tentativa.*`; `ColetaRecusadaException` não se repete) e limite de requisições por conector (`gf.ingestao.limite-padrao`, `gf.ingestao.limites.<codigo>`). As coletas de um ciclo rodam em paralelo (`gf.ingestao.coletas-simultaneas`).
- O dado bruto é sempre gravado (`coleta_bruta.conteudo`, com SHA-256) e não sai pela API. O evento sai depois da confirmação do broker; o que ficar sem confirmação é republicado pelo agendador.
- API: `GET/POST /api/v1/fontes`, `PUT /api/v1/fontes/{id}` (GESTOR; ANALISTA lê), `GET /api/v1/fontes/conectores` e `GET /api/v1/coletas`. Base mínima para a T020, que faz o catálogo completo e a tela.
- Premissas provisórias (configuráveis): 3 tentativas, espera de 5 s dobrando até 1 min, timeout de 30 s e 30 requisições por minuto por conector até cada conector ter o limite do contrato (T013).
- Testes: `PoliticaDeNovaTentativaTest`, `LimiteDeRequisicoesTest`, `PlanoDeColetasTest`, `FonteDadosTest`, `ExecutorDeConectorTest` e `IngestaoIT` (RabbitMQ e PostgreSQL com Testcontainers; conector falso `ConectorProgramavel` e `ProcessadorDeTeste` em `suporte/`), além da matriz de perfis. `./mvnw verify` e `npm run verify` passando.
- Limitação conhecida: coleta interrompida no meio fica `EM_ANDAMENTO` e a janela não roda de novo (mostrar no painel da T019).
