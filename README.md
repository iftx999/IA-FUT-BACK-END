# Gestão de Futebol com IA

Especificação e tarefas de desenvolvimento. O Claude Code lê o `CLAUDE.md` em toda sessão. As tarefas ficam em `tasks/`, em ordem de dependência.

## Como usar com o Claude Code

1. Descompacte na raiz do repositório.
2. Peça: "Execute a tarefa `tasks/fase-1-mvp/T001-setup-repositorio-e-ci.md`".
3. Ao fim de cada tarefa, revise o PR, confira os critérios de aceite e passe para a próxima.
4. Cada fase só começa depois do gate da fase anterior.

## Como executar localmente

Pré-requisitos: Java 21, Node 22 e Docker.

```bash
cp .env.example .env
docker compose up -d --wait            # PostgreSQL (5433), RabbitMQ (5672) e Mailpit (8025)
(cd backend && ./mvnw spring-boot:run) # API em http://localhost:8080
(cd frontend && npm ci && npm start)   # app em http://localhost:4200
```

- Saúde: http://localhost:8080/actuator/health
- OpenAPI: http://localhost:8080/api/v1/docs (Swagger UI em `/api/v1/swagger-ui.html`)
- Verificação completa: `cd backend && ./mvnw verify` e `cd frontend && npm run verify`.
- Login local: `gestor@local.dev` ou `gestor@visitante.dev` (clubes diferentes), senha `gestor-local-123`.
- Volume criado antes da T003: recrie com `docker compose down -v`, porque o papel da aplicação só é criado em volume novo.

O projeto é publicado em dois repositórios: [IA-FUT-BACK-END](https://github.com/iftx999/IA-FUT-BACK-END) (tudo, menos o front) e [IA-FUT-FRONT-END](https://github.com/iftx999/IA-FUT-FRONT-END). `infra/publicacao/preparar.sh` separa o conteúdo.

A lista completa de comandos está na seção "Comandos" do `CLAUDE.md`. O CI (`.github/workflows/ci.yml`) roda build, testes, lint e varredura de dependências em todo PR.

## Roadmap

| Fase | Foco | Gate para a próxima |
|---|---|---|
| 1 · MVP | Elenco, calendário, cartões, lesões, campo tático, alertas básicos, tabela do campeonato | Dados do elenco validados pelo clube |
| 2 · Dados | Fila de eventos, primeira fonte oficial ou API, rastreio de cada dado, carga e fadiga por regras | Cada dado com fonte e nível de confiança |
| 3 · IA | Catálogo de fontes, verificação cruzada, relatório automático do adversário | Cada afirmação cita a fonte no relatório |
| 4 · Tática | Escalação provável do adversário, cruzamento com o elenco, WhatsApp, GPS, cenários | |
| 5 · Operação | Usuários, senhas, clube novo e o que falta para pôr no ar | |

## Fase 1 · MVP (`tasks/fase-1-mvp/`)

| # | Tarefa | Depende de |
|---|---|---|
| T001 | Setup do repositório, ambiente local e CI | |
| T002 | Autenticação e perfis de acesso | T001 |
| T003 | Clube e isolamento multi-clube (RLS) | T002 |
| T004 | Tema do clube | T003 |
| T005 | Atletas e contratos | T003 |
| T006 | Competições, partidas e calendário | T003 |
| T007 | Cartões e suspensão | T005, T006 |
| T008 | Lesões e tratamento | T005 |
| T009 | Campo tático e escalação | T005, T007, T008 |
| T010 | Alertas e notificações básicos | T007, T008 |
| T011 | Tabela do campeonato | T006 |

Ordem sugerida: T001, T002, T003, depois T004, T005 e T006 em qualquer ordem, depois T007 e T008, por fim T009, T010 e T011.

## Fase 2 · Dados (`tasks/fase-2-dados/`)

| # | Tarefa | Depende de |
|---|---|---|
| T012 | Ingestão base: fila de eventos, agendador e porta de conector | Gate da fase 1 |
| T013 | Primeiro conector oficial ou API e reconciliação de nomes | T012 |
| T014 | Fatos verificados e rastreabilidade | T013 |
| T015 | Importação automática de partidas e conciliação da tabela | T013, T014, T011 |
| T016 | Carga de treino e minutos jogados | T005, T006 |
| T017 | Fadiga por regras configuráveis | T016, T009 |
| T018 | Alertas de fadiga e de falha de coleta, e alertas por evento | T012, T017, T010 |
| T019 | Painel de saúde das fontes | T012, T014 |
| T035 | Clube a partir da fonte: competições e calendário | T013, T015, T019 |
| T036 | Elenco sugerido pela fonte | T035, T005 |

## Fase 3 · IA (`tasks/fase-3-ia/`)

| # | Tarefa | Depende de |
|---|---|---|
| T020 | Catálogo de fontes configurável | Gate da fase 2, T019 |
| T021 | Serviço de IA base | T012 |
| T022 | Extração de fatos a partir de texto | T020, T021 |
| T023 | Verificação cruzada e níveis de confiança | T014, T022 |
| T024 | Pipeline de métricas do adversário | T015, T023 |
| T025 | Geração do relatório do adversário | T021, T023, T024 |
| T026 | Relatório automático após cada jogo | T012, T015, T025, T018 |
| T027 | Bola parada: batedores de falta, pênalti e escanteios | T024, T025 |
| T028 | Tela do relatório e envio à comissão técnica | T025, T026 |

## Fase 4 · Tática (`tasks/fase-4-tatica/`)

| # | Tarefa | Depende de |
|---|---|---|
| T029 | Escalação provável do adversário no campo tático | Gate da fase 3, T009, T023 |
| T030 | Cruzamento com o seu elenco | T025, T029 |
| T031 | Canal WhatsApp | T018 |
| T032 | Integração com GPS e carga | T016, T017 |
| T033 | Cenários da tabela do campeonato | T015 |
| T034 | Campo tático avançado | T009, T029 |

## Fase 5 · Operação (`tasks/fase-5-operacao/`)

| # | Tarefa | Depende de |
|---|---|---|
| T037 | Gestão de usuários e senhas | T002, T003, T010 |
| T038 | Cadastro de clube novo | T003, T037 |
| T039 | Implantação e backup | T037, T038 |
| T040 | Dados pessoais do atleta: cópia e pedidos | T005, T008, T037 |
| T041 | Verificação em duas etapas | T037, T039 |

## Documentos

| Arquivo | Conteúdo |
|---|---|
| `docs/00-visao.md` | Visão, perfis, módulos, campo tático e tema do clube |
| `docs/01-arquitetura.md` | Estilo arquitetural e tecnologias |
| `docs/02-modelo-de-dados.md` | Entidades do núcleo |
| `docs/03-coleta-e-verificacao.md` | Catálogo de fontes, verificação cruzada e reconciliação |
| `docs/04-ia-adversario.md` | Relatório do adversário e fluxo automático pós-jogo |
| `docs/05-notificacoes.md` | Alertas, prioridades e regras de entrega |
| `docs/06-seguranca-e-lgpd.md` | Segurança, dado de saúde, marcas e checklist |
| `docs/07-modelo-de-tarefa.md` | Formato das tarefas e como escrever novas |
| `docs/08-regras-disciplinares.md` | Cartões, suspensão e pendurados |
| `docs/09-carga-de-treino.md` | Carga de treino, minutos jogados e modelo de CSV |
| `docs/10-fadiga.md` | Fadiga por regras: níveis, motivos e regras configuráveis |
| `docs/13-usuarios-e-clubes.md` | Convites, senhas, situação dos usuários e comando de clube novo |
| `docs/14-implantacao.md` | Pôr no ar, atualizar, backup e restauração |
| `docs/15-dados-pessoais.md` | Cópia dos dados do atleta e pedidos de acesso e correção |
| `docs/adr/` | Decisões de arquitetura e lista dos ADRs esperados |

## Decisões em aberto

- Fontes iniciais de dados: só oficiais e API paga, ou também imprensa (T013, T020).
- Quem pode adicionar fontes novas ao catálogo: implementado como regra por clube, padrão gestor e analista (ADR 0012, T020). Falta confirmar o padrão e os pesos por tipo.
- Canal prioritário de notificação: app, e-mail ou WhatsApp. O WhatsApp está pronto, desligado até contratar (T031, ADR 0016). Faltam: a tarifa oficial em reais, quem paga, o limite por clube (provisório: 200 mensagens por dia, aviso em 80%) e a validação do texto da autorização pelo jurídico.
- Objetivo: produto para vender a clubes, portfólio ou uso próprio.
- Orçamento para dados esportivos pagos, incluindo eventos de bola parada (T013, T027).
- Limites padrão de fadiga, a definir com a preparação física (T017).
- Modelo de LLM, por custo e qualidade em português (T021): proposto Claude Opus 5.5, trocável por configuração (ADR 0013). Falta rodar o golden set com os modelos reais (custa) e decidir.
- Selos do relatório do adversário (ADR 0014): resultado da API esportiva sai "não confirmado" até outra fonte confirmar; status do próprio elenco sai "confirmado oficial". Confirmar com a comissão técnica.
- Forma recente do dossiê: últimos 5 jogos (`ADVERSARIO_JOGOS_NA_FORMA`), a confirmar com a comissão técnica.
- Relatório automático (T026): revisões em 48 h, 24 h e 2 h (da tarefa) e premissas operacionais em `gf.adversario.automatico.*`: espera de 15 min pelas coletas do relatório inicial, revisão 20 min depois do marco, 3 tentativas a cada 10 min. Revisão sem mudança não avisa. Confirmar com a comissão técnica.
- Bola parada (T027, ADR 0015): sem orçamento e licença confirmados para um provedor de eventos detalhados, o pênalti vem da API-Football e faltas e escanteios saem "sem dado". Confirmar com o responsável. Mínimo de cobranças para mostrar os batedores de pênalti: 1 (`gf.adversario.minimo-de-penaltis`), confirmar com a comissão técnica.
- Leitura do relatório do adversário (T028): por padrão só gestor, comissão técnica e analista; o gestor pode liberar preparação física e médico. Confirmar o padrão.
- Escalação provável do adversário (T029): histórico de 5 escalações (`ADVERSARIO_ESCALACAO_JOGOS_DE_HISTORICO`) para a formação mais usada e os substitutos, a confirmar com a comissão técnica.
- Cruzamento com o elenco (T030): amostra mínima de 3 jogos e diferença mínima de 0,25 gol por jogo para virar risco ou vantagem (`gf.adversario.cruzamento.*`), a confirmar com a comissão técnica.
- Cenários da tabela (T033): só certezas matemáticas, sem probabilidade. Decidir se vale investir num modelo de probabilidade validado. Confirmar também a ordem de desempate e as zonas de cada competição, porque elas mudam o cenário.
- Campo tático avançado (T034): duas versões por jogo (A e B), limite de 30 setas por versão (`TATICA_MAXIMO_SETAS`) e três tipos de seta (deslocamento, apoio e marcação). Confirmar com a comissão técnica.
- Acesso (T037, ADR 0017): convite vale 72 h, recuperação 1 h, senha de 10 caracteres ou mais, pausa de 15 min após 10 senhas erradas. Confirmar os valores.
- Verificação em duas etapas (T041, ADR 0019): opcional para todos. Decidir se médico e gestor serão obrigados (`SEGUNDO_FATOR_PERFIS`).
- Implantação (T039, ADR 0018): qual servidor e domínio, para onde vai a cópia externa do backup, dias de guarda (provisório: 14) e limites por endereço de rede (provisório: 20 tentativas de acesso por minuto).
- Dados pessoais do atleta (T040): prazo de 15 dias para responder (`PRIVACIDADE_PRAZO_DO_PEDIDO_DIAS`), exclusão e prazo de guarda, base legal e texto de consentimento. Confirmar com o jurídico.
- Escopo: só profissional masculino, ou também base e feminino.
- Template de front-end (ng-matero ou Sakai-NG): confirmar licença e versão do Angular (T001).
- Sistema de GPS do clube (T032).
