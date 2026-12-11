# Gestão de Futebol com IA

Plataforma para clubes da Série A e B do Brasileirão. Une a gestão do elenco (cartões, lesões, carga, tática, calendário) com uma IA que coleta, verifica e analisa informações do próximo adversário. Cada clube é um tenant isolado.

Visão completa em `docs/00-visao.md`. Tarefas em `tasks/` (fases 1 a 5). Comece sempre pelo `README.md`.

Documentos de referência: `docs/01-arquitetura.md`, `docs/02-modelo-de-dados.md`, `docs/03-coleta-e-verificacao.md`, `docs/04-ia-adversario.md`, `docs/05-notificacoes.md`, `docs/06-seguranca-e-lgpd.md`, `docs/08-regras-disciplinares.md`, `docs/09-carga-de-treino.md`, `docs/10-fadiga.md`, `docs/13-usuarios-e-clubes.md`, `docs/14-implantacao.md`, `docs/15-dados-pessoais.md`. Formato das tarefas em `docs/07-modelo-de-tarefa.md`.

## Como trabalhar neste repositório

1. Leia a tarefa em `tasks/` antes de escrever código. Respeite "Escopo" e "Fora de escopo".
2. Confira as dependências da tarefa. Não comece uma tarefa cujas dependências não estão concluídas.
3. Implemente em passos pequenos, com testes junto do código.
4. Ao terminar, marque os critérios de aceite, mude o `Status` da tarefa para `concluída` e rode o build completo.
5. Dúvida de regra de negócio ou decisão em aberto: pergunte, não invente. Registre decisões de arquitetura em `docs/adr/`.
6. Cada fase só começa depois do gate da fase anterior (ver `README.md`).
7. Nunca invente valores de regra (limites de fadiga, prazos, critérios de desempate). Se o valor não foi definido, implemente como configuração e deixe a decisão registrada como em aberto.
8. Antes de integrar qualquer fonte externa, verifique termos de uso e licença. Prefira API e RSS a scraping.
9. Dado clínico nunca vai para logs, notificações, outras telas nem para o LLM. Veja `docs/06-seguranca-e-lgpd.md`.

## Stack

- Back-end: Java 21, Spring Boot 4 (ver ADR 0001), Spring Security, Spring Data JPA, Flyway.
- Front-end: Angular (versão estável atual), TypeScript estrito, Angular Material com identidade visual própria (ADR 0004).
- Banco: PostgreSQL (Row-Level Security por clube).
- Serviço de IA (fase 3): Python 3.12 com FastAPI e Pydantic, LLM pela API da Anthropic (ADR 0013).
- Fila de eventos (fase 2): RabbitMQ (ADR 0008).
- Testes: JUnit 5, Mockito, Testcontainers; front com Vitest e Playwright nos fluxos críticos.

## Estrutura

```
backend/      monólito modular Spring Boot
frontend/     app Angular
ia-service/   serviço de IA (fase 3)
docs/         visão, arquitetura, modelo de dados, ADRs
tasks/        tarefas por fase
```

## Regras de back-end

- Regras de negócio (cartão, suspensão, fadiga) ficam em classes de domínio puras, sem dependência de framework. Provedores externos entram por portas e adaptadores (arquitetura hexagonal).
- Camadas: controller recebe e responde, caso de uso orquestra e controla a transação, domínio decide, repositório persiste. Entidade nunca vai direto para a API: use DTOs.
- API REST versionada em `/api/v1`, contrato em OpenAPI, erros no formato Problem Details, paginação em toda lista.
- Validação na borda com Bean Validation. Invariantes dentro do domínio.
- Segurança por padrão: autenticação com JWT, autorização por perfil, filtro de `clube_id` em toda consulta e Row-Level Security no banco.
- Dado médico (lesão e tratamento) só é visível ao perfil MEDICO. Os demais veem apenas o status do atleta. Todo acesso ao detalhe é registrado em auditoria.
- Banco versionado com Flyway. Nunca alterar o banco manualmente. Atenção a N+1 e a índices.
- Logs estruturados com identificador de correlação. Segredos e configuração por ambiente, nunca no repositório.
- Testes: unitários no domínio e de integração com Testcontainers (PostgreSQL). Regra de negócio sem teste não é aceita.

## Regras de front-end

- TypeScript com `strict` ligado e sem `any`. O cliente da API é gerado a partir do OpenAPI.
- Organização por funcionalidade: componentes standalone, rotas com carregamento sob demanda, uma pasta por módulo.
- Componentes de apresentação só recebem dados e emitem eventos. Componentes de container falam com serviços. Estado com signals; NgRx só se a complexidade pedir.
- Formulários reativos, interceptors para autenticação e erros, guards por perfil. A autorização real é sempre do back-end.
- `OnPush`, listas com `track`, carregamento sob demanda.
- Acessibilidade e uso confortável no celular.
- Dado médico nunca em armazenamento local do navegador.
- Tema do clube por variáveis CSS. As cores de status (fadiga, cartões, alertas) são fixas e o tema do clube não as altera.
- Componentes do Angular Material com a identidade do projeto (ADR 0004): classes globais `painel`, `pagina-topo`, `camisa`, `formulario-grade` e `segmentado` (abas em `mat-button-toggle-group`) em `styles.scss`; ícones só por `<app-icone>`. Nada de biblioteca de UI com licença comercial.

## Regras comuns

- Git: branches curtas, pull request com revisão e commits no padrão Conventional Commits.
- CI em todo PR: build, testes, lint, análise estática e varredura de dependências.
- Dependências (`docs/06-seguranca-e-lgpd.md`): ação do CI fixada pelo commit e imagem pelo digest, com a versão ao lado; mudou o `pyproject.toml`, rode `ia-service/travar.sh`. Versão nova só com 7 dias ou mais, salvo correção de segurança.
- Definição de pronto: código revisado, testes passando, contrato OpenAPI atualizado, nenhuma regra de negócio sem teste.
- LGPD desde o início: dados mínimos, consentimento do atleta e trilha de auditoria.

## Comandos

Pré-requisitos: Java 21, Node 22 e Docker. O Maven vem pelo wrapper (`./mvnw`).

| O quê | Comando (a partir da raiz) |
|---|---|
| Subir PostgreSQL (5433), RabbitMQ (5672, painel 15672) e Mailpit | `cp .env.example .env && docker compose up -d --wait` |
| Rodar o back-end (porta 8080) | `cd backend && ./mvnw spring-boot:run` |
| Back-end com banco em container descartável | `cd backend && ./mvnw spring-boot:test-run` |
| Build + testes + lint do back-end | `cd backend && ./mvnw verify` |
| Criar um clube e convidar o primeiro gestor | `java -jar backend/target/backend-*.jar criar-clube --time=... --serie=A --gestor=... --email=...` (`docs/13-usuarios-e-clubes.md`) |
| Separar o projeto nos dois repositórios do GitHub (não envia) | `infra/publicacao/preparar.sh` |
| Só testes unitários do back-end | `cd backend && ./mvnw test` |
| Corrigir formatação Java | `cd backend && ./mvnw spotless:apply` |
| Instalar dependências do front | `cd frontend && npm ci` |
| Rodar o front (porta 4200, proxy para o back) | `cd frontend && npm start` |
| Format + lint + testes + build do front | `cd frontend && npm run verify` |
| Corrigir formatação do front | `cd frontend && npm run format` |
| Testes de ponta a ponta (Playwright; back-end na 8080, de preferência `spring-boot:test-run -Dspring-boot.run.profiles=local`, com `API_FOOTBALL_URL=http://localhost:8091`, `API_FOOTBALL_CHAVE` qualquer, `API_FOOTBALL_COLETAS_POR_PERIODO=100` e `ADVERSARIO_ESCALACAO_MONITOR_INTERVALO=PT10S`; serviço de IA simulado na 8090; igual ao job `e2e` do CI) | `cd frontend && npm run e2e` |
| Atualizar o contrato OpenAPI (`docs/api/openapi.json`) | `cd backend && ./mvnw verify -Dopenapi.atualizar=true` |
| Regenerar o cliente da API no front | `cd frontend && npm run api:gerar` |
| Testes, lint e tipos do serviço de IA | `cd ia-service && .venv/bin/pytest && .venv/bin/ruff check src tests && .venv/bin/mypy` (ambiente: `python3 -m venv .venv && .venv/bin/pip install --require-hashes -r requirements-dev.txt && .venv/bin/pip install --no-deps --no-build-isolation -e .`) |
| Golden set do serviço de IA (simulado; com `IA_PROVEDOR=anthropic`, o modelo real) | `cd ia-service && .venv/bin/python -m ia_service.golden` |

Endereços locais: saúde em `/actuator/health`, OpenAPI em `/api/v1/docs`, Swagger UI em `/api/v1/swagger-ui.html`.

Usuários de desenvolvimento (só no perfil `local`, usado pelo `spring-boot:run`), senha `gestor-local-123`: um GESTOR em cada clube fictício (`gestor@local.dev` e `gestor@visitante.dev`) e, no Clube Local, um de cada outro perfil (`medico@`, `comissao@`, `preparacao@` e `analista@local.dev`). Variáveis obrigatórias fora do perfil local: `JWT_SEGREDO` (32+ caracteres), `DB_URL`, `DB_USER`/`DB_PASSWORD` (papel da aplicação, sujeito à RLS) e `DB_ADMIN_USER`/`DB_ADMIN_PASSWORD` (dono das tabelas, só para o Flyway). Volume local anterior à migração V3: recrie com `docker compose down -v`.

Fluxo ao mudar a API: altere o back, rode `./mvnw verify -Dopenapi.atualizar=true`, depois `npm run api:gerar` no front. O teste `ContratoOpenApiIT` falha se o contrato versionado ficar desatualizado, e o CI falha se o cliente gerado não bater com o contrato. DTOs de saída terminam em `Resposta`: todos os campos deles saem obrigatórios no contrato.

Multi-clube (ADR 0003): toda tabela de negócio nova tem `clube_id UUID NOT NULL REFERENCES clube (id)`, índice em `clube_id` e, na mesma migração, `SELECT habilitar_isolamento_por_clube('tabela');`. Repositórios também filtram por `clube_id` (use `ContextoDeClube.clubeAtual()`). Acesso a dados só dentro de transação. O teste `CoberturaDeRlsIT` falha se a convenção for quebrada. Tarefas internas sem requisição (seed, agendamentos) usam `ContextoDeClube.executarComo(clubeId, ...)`.

Contrato da API: todo endpoint declara `@Operation(operationId = "...")` explícito e único (verbo + recurso, ex.: `listarAtletas`), porque ele vira o nome da função no cliente gerado. O build falha sem ele. Datas de negócio (hoje, aniversário, rodada) usam `Calendario.hoje()`, no fuso America/Sao_Paulo; instantes técnicos ficam em UTC. Data e hora de partida trafegam como instante UTC; o front converte de e para o horário de Brasília em `features/calendario/datas.ts`, independente do fuso do navegador.

Usuários (T037, ADR 0017): convidar, mudar perfil e encerrar acesso passam por `GestaoDeUsuarios`, que trava os gestores ativos e confere o autor entre eles; senha (link, recuperação e troca) é do `SenhaServico`. Convidado tem `ativo = false`. Link só como hash, nunca em resposta ou log; o valor vai depois do `#`. Clube nasce só pelo comando `criar-clube` (`CadastroDeClube`), que sobe a aplicação com `gf.agendamentos.ativos=false`. E-mail sai pela porta `CanalEmail` do `compartilhado`. No Playwright, a caixa de e-mail é o Mailpit do back-end, com `MAILPIT_PORTA_API=8025`. No front, recusa com mensagem do back-end usa `mensagemDoErro`.

Verificação em duas etapas (T041, ADR 0019): `SegundoFatorServico` ativa, confere e remove; toda sessão nasce na `EmissaoDeSessao`, que dá token sem perfil a quem é obrigado e não ativou. Rota nova para esse token entra na `ConfiguracaoSeguranca`; as demais exigem um perfil. Segredo e códigos nunca em log, trilha ou resposta fora da ativação. No front, sessão nova devolvida pela API entra por `Sessao.adotar`.

Dados pessoais do atleta (T040, `docs/15-dados-pessoais.md`): tabela nova com dado de atleta entra na cópia pela porta `DadosDoAtleta`, implementada no módulo dono (`CoberturaDosDadosDoAtletaIT` confere as chaves estrangeiras). Lesão e tratamento nunca passam por ela: a parte clínica é `listarLesoesDoAtleta`, com MEDICO e auditoria. Pedido concluído é imutável (o papel da aplicação só atualiza as colunas da conclusão).

Times (ADR 0005): `time_futebol` é global e imutável pela API; os 40 times da Série A e B vêm na V5. Corrigir ou acrescentar times da carga inicial é sempre por migração nova. Nos testes, `Cenario.novoTime()` cria times com nome único.

Dado de saúde (ADR 0006): tipo de lesão e tratamento só existem no módulo `medico`; outros módulos usam a porta `ConsultaMedica` ou `GET /api/v1/indisponibilidades`. Toda leitura do detalhe clínico grava `AcessoDadoMedico`.

Alertas (T010 e T018, ADR 0007 e 0010): chegam pela fila. Evento que sai do processo implementa `EventoDeIntegracao` (nome estável, sem dado clínico), tem um bean `TipoDeMensagem` no módulo que o publica e é publicado com `PublicadorDeEventos` dentro da transação do fato (vai para a caixa de saída `evento_saida`). O `ReceptorDeEventos` traduz em `Fato` e chama `AlertaServico.registrar`. Alerta novo = novo `Fato` + regra padrão em `RegraAlerta.padrao` + tradução no `ReceptorDeEventos` + valor no CHECK de `tipo` (migração). Deduplicação no banco (`evento_processado` + chave do fato), sem Redis. Nos testes, `FilaDeEventos.aguardarAlertas(clube)` antes de conferir notificações. E-mail local: Mailpit do `docker-compose` (caixa em http://localhost:8025); nos testes, `CaixaDeEmail`.

Importação (T013, `docs/03-coleta-e-verificacao.md`): todo conector entrega a resposta original da fonte, e um `LeitorDeDados` a traduz para `DadosImportados` (formato padrão). O `ImportadorDeColeta` grava através dos serviços de calendário e disciplina, nunca direto nas tabelas, e liga cada item ao id da fonte em `equivalencia_externa` (é isso que impede duplicar). Nome que não for idêntico e único vai para a revisão do analista, nunca por palpite. Nos testes, o conector `teste` fala o formato padrão (`importacao/rodada.json`).

Fatos verificados (T014, módulo `verificacao`): todo dado externo gravado pela importação vira `FatoVerificado` (um por fonte, tipo e id na fonte; reimportar atualiza) por meio do `RegistroDeFatos`, na transação da coleta. Confiança inicial em `AtribuicaoDeConfianca`: só fonte `OFICIAL` gera `OFICIAL`, o resto é `RUMOR` até a fase 3. URL só pela `UrlPublica` (sem query nem credenciais). `fato_coleta` liga fato e coletas. Telas mostram a origem com `app-selo-origem` (`features/fatos`), via `GET /fatos/origens`, sem URL.

Painel de fontes (T019): o estado de cada fonte é calculado na consulta (`SaudeDaFonte`, `ColetasBrutas.estatisticas`). Ação do analista sobre a coleta (reexecutar, pausar, ligar nome, resolver conflito) passa pelo `RegistroDeAcoes`, que é o histórico. A reexecução é uma coleta nova com `reexecucao_de`: a janela única vale só para as agendadas. Conflitos de fontes ficam em `conflito_em_revisao`, que vem da fila `gf.ingestao.conflitos.revisao`.

API-Football (ADR 0011): conector `api-football` em `ingestao/adaptadores/apifootball` e leitor `LeitorApiFootball`. A liga e a temporada vêm da URL da fonte; a chave, de `API_FOOTBALL_CHAVE`. Nos testes, `ServidorDaApiFootball` serve as respostas reais gravadas em `src/test/resources/api-football` (Série A 2024). Nunca chame a API real nos testes. Demonstração com um clube real: `SEED_CLUBE_REAL=Fortaleza` no perfil local cria o clube ligado ao time do cadastro (`gestor@fortaleza.dev`); o roteiro `../demo/preparar-fortaleza.py` configura a fonte e importa a Série A 2024.

Clube pela fonte (T035): `CatalogoDaFonte` (busca de equipe, campeonatos e jogos, com cache) e `ClubePelaFonte` montam competição, fonte e equivalências a partir da escolha do gestor e disparam a primeira coleta com `ColetaServico.coletarAgora`. Os testes de integração que falam com a API-Football estendem `ComApiFootballLocal`, que compartilha o servidor local e o contexto.

Elenco pela fonte (T036): `ElencoPelaFonte` lista `CatalogoDaFonte.elenco` (elenco atual) com `nascimentos` (por temporada; o que o plano recusar vira `aviso`, nunca erro) e monta as linhas no domínio puro `SugestaoDeElenco` (no elenco pelo id da fonte, homônimo único e sem ligação, posição sugerida só para goleiro via `PosicaoGeral`). Adicionar e ligar gravam a equivalência `ATLETA` pelo `LigacoesDoGestor` em todas as fontes `api-football` do clube. O gerador do cliente perde o `| null` de objeto anulável: o front usa os tipos locais `AtletaDaFonte` e `ElencoDaFonte`.

Catálogo de fontes (T020, ADR 0012): quem adiciona é regra do clube (`regra_catalogo_fontes`, padrão `GESTOR_E_ANALISTA`), checada no `@PreAuthorize` pelo bean `permissaoDoCatalogo`. `FonteDadosServico.cadastrar` exige `direitoDeColetaConfirmado`, aplica a `PoliticaDoCatalogo` (peso padrão por tipo em `gf.fontes.peso-padrao`; imprensa sempre `SO_ALERTAR`) e chama `ConectorDeFonte.verificarUrl` fora da transação. URL de usuário passa por `EnderecoDeFonte` (sem endereço interno). Conector `rss` em `ingestao/adaptadores/rss`; nos testes, `ServidorDeFeeds` e `gf.conectores.rss.hosts-liberados: 127.0.0.1`.

Serviço de IA (T021, ADR 0013): `ia-service/` (FastAPI) com contrato em `docs/api/ia-service.openapi.json`, conferido pelos testes do serviço (`IA_ATUALIZAR_CONTRATO=1 .venv/bin/pytest tests/test_contrato.py` para atualizar) e pelo `ContratoDoServicoDeIaTest` no back-end. O back-end só usa a porta `ServicoDeIa` (módulo `ia`, cliente `ClienteDoServicoDeIa`, `gf.ia.*`). No serviço, toda tarefa passa pelo `Executor` (formato Pydantic + regras da tarefa + novas tentativas); prompt novo = `prompts/<tarefa>/v<N+1>.md` e rodar o golden set (`python -m ia_service.golden`). LLM só pela interface `ClienteLLM`; nos testes, `ClienteSimulado`. Nunca chame o LLM real nos testes nem registre texto ou resposta do LLM em log.

Extração de texto (T022, módulo `extracao`): itens de feed viram `texto_coletado` (processador `extracao-textos`); o `ExtratorDeFatos` chama a IA fora de transação e grava por `RegistroDeFatos.registrarDoTexto` (especulado é sempre RUMOR). Nomes citados passam por `NomesCitados` (atleta só do próprio clube). O texto é apagado depois da extração. Nos testes, `IaProgramavel` substitui o serviço de IA e o agendador fica desligado (chame `extrairDoClube`).

Verificação cruzada (T023, `docs/03-coleta-e-verificacao.md`): confiança e situação (VIGENTE, EM_CONFLITO, CONTESTADO, SUBSTITUIDO) saem do domínio puro `VerificacaoCruzada`, por assunto (`AssuntoDoFato`); nada de LLM. Todo fato gravado passa pelo `RegistroDeFatos`, que grava o histórico (`fato_historico`) e chama `VerificacaoDeFatos`. Mudança de fonte no catálogo publica `FonteAlterada` (marca `reavaliar`). Conflito novo publica `FatosEmConflito` (sem motivo clínico). Padrões em aberto em `gf.verificacao.*`.

Dossiê do adversário (T024, módulo `adversario`, `docs/04-ia-adversario.md`): números do relatório calculados por código no domínio puro `CalculoDoDossie`, nunca pelo LLM. Toda métrica é `Metrica` (valor, `semDado` com o motivo, `origens` em partidas e fatos); dado ausente é "sem dado", nunca estimado. Cada geração grava uma versão nova em `dossie_adversario` (nada se altera nem apaga); `formato` muda quando um campo mudar de sentido. Padrões em `gf.adversario.*`. No front, os tipos locais de `features/adversario/rotulos.ts` devolvem o `| null` que o gerador perde.

Relatório do adversário (T025, ADR 0014, `docs/04-ia-adversario.md`): `MontagemDoRelatorio` (puro) transforma dossiê, selos e status do elenco em itens com id (`C1`, `J2`...), números já escritos, selo e origens; "sem dado" é frase fixa do sistema, nunca do LLM. O serviço de IA redige só as seções com itens; o back-end valida de novo com `ValidacaoDoRelatorio` (mesma regra de números do Python) antes de gravar em `relatorio_adversario`. Afirmação vale pelo selo mais fraco dos itens citados. Do elenco só vai o status. Nos testes, `IaProgramavel.relatarCom` (padrão: rascunho literal, como o LLM simulado).

Relatório automático (T026, `docs/04-ia-adversario.md`): o `PartidaEncerrada` de jogo do clube abre uma execução em `relatorio_automatico` na transação do encerramento (`RelatorioAutomaticoServico.aoEncerrar`); o agendador (`avancarTodos`, desligado no `test`: chame `avancarDoClube`) acha o próximo jogo (`ProximoConfronto`), coleta, extrai, gera e publica `RelatorioAutomaticoPublicado`/`RelatorioAutomaticoPendente` (alertas `RELATORIO_*`). Geração pelo sistema usa os métodos `gerarSemChecarPerfil` dos serviços de dossiê e relatório (sem `@PreAuthorize`; nunca numa rota). "O que mudou" compara itens, não o texto do LLM. Alerta com destino tem `Fato.link()` (caminho do app), que vira `notificacao.link`.

Bola parada (T027, ADR 0015): o `LeitorApiFootball` lê os pênaltis (gol de pênalti e pênalti perdido, sem disputa) para `DadosImportados.Penalti`; a importação grava cada cobrança como fato `PENALTI`, e o `CalculoDoDossie` monta `BolaParada` (pênaltis com cobradores e origens; faltas e escanteios são estrutura e saem sempre "sem dado" até haver provedor de eventos detalhados). Seção `BOLA_PARADA` no relatório (itens `B1`...). Sem cobrança registrada é "sem dado", nunca zero. Dossiê antigo lê `bolaParada` nulo como "sem dado".

Tela do relatório (T028): quem lê é regra do clube (`regra_relatorio_adversario`), checada no `@PreAuthorize` pelo bean `permissaoDoRelatorio`; nova leitura de dado do adversário usa o mesmo bean. No front, requisição cuja permissão depende do clube passa `telaExplicaO403()` como contexto: sem isso o interceptor leva a "acesso negado". PDF é a impressão do navegador (`@media print`).

Escalação provável do adversário (T029, `docs/04-ia-adversario.md`): a escalação usada vem dos `lineups` da API-Football como fato `ESCALACAO` (texto em `EscalacaoEmTexto`). `CalculoDaEscalacaoProvavel` (puro) monta os 11 na consulta, nunca por palpite: vaga sem substituto fica em aberto e sem escalação é "sem dado". Nomes de fontes diferentes só se comparam por `NomeDeJogador`. `MonitorDaEscalacaoProvavel` (desligado no `test`: chame `reavaliar`) publica `EscalacaoProvavelAlterada`. No front, `Gramado` é o campo vazio que os dois lados usam.

Cruzamento com o elenco (T030, `docs/04-ia-adversario.md`): `CalculoDoCruzamento` (puro) gera itens `RISCO`, `ATENCAO` e `VANTAGEM` com origens; o LLM só sugere citando um deles (regra igual no Python e na `ValidacaoDoRelatorio`). Do elenco só vão nome, posição, status e nível de fadiga. Descarte da comissão em `sugestao_descartada`, ligado aos itens (`SugestaoDescartada.chaveDe`), nunca ao texto do LLM. Padrões em aberto em `gf.adversario.cruzamento.*`.

Canal WhatsApp (T031, ADR 0016, `docs/05-notificacoes.md`): porta `CanalWhatsapp`, adaptador da Meta. Só envia com consentimento confirmado por código, e o despacho confere de novo antes de cada mensagem. Telefone sempre pelo tipo `Telefone` (mascarado no `toString`) e cifrado no banco. Texto novo ou alterado: mude `ModeloDeMensagem` e `docs/whatsapp-modelos.md` juntos, sem dado clínico. Nunca chame a Meta em teste.

Resultados importados (T015): resultado vindo de fonte entra por `PartidaServico.registrarResultadoImportado`; o da tela, por `registrarResultado`, que marca `resultadoManual`. A importação nunca troca lançamento manual em silêncio (`gf.importacao.resultado-manual`). A classificação oficial do formato padrão é conferida por `ConferenciaDaTabelaServico` (domínio `ConferenciaDaTabela`), e a divergência publica `TabelaDivergente`. Conflito detectado dentro de transação é publicado com `PublicadorDeEventos` (`ConflitoDeFontes` é `EventoDeIntegracao`). Coleta depois do jogo = antecedência negativa. Nos testes, `EncerramentosDePartida` conta os `PartidaEncerrada`.

Classificação (T011): calculada das partidas encerradas, nunca gravada. Ordem de desempate e zonas são por competição (`/competicoes/{id}/regras-classificacao`); a ordem padrão e a pontuação ficam em `gf.classificacao.*`. Fixture de teste: `classificacao/campeonato-curto.json`.

Cenários da tabela (T033, `docs/11-cenarios-da-tabela.md`): `SimulacaoDaTabela` (pura, determinística) só diz "garantido" ou "impossível" com prova; dúvida sai como `INDEFINIDO`. Sem probabilidade. Calendário incompleto não gera cálculo. O LLM só reescreve as frases de `TextoDoCenario`; a regra de validação é a mesma em `tarefas/cenario.py` e `ValidacaoDaExplicacao`: mude os dois.

Tema do clube (T004): cores e escudo vêm de `/clube`; `core/tema/cores.ts` calcula tons e contraste AA e `TemaDoClube` aplica as variáveis na raiz. Modo escuro pela classe `tema-escuro` (`ModoDeCor`). Nas telas, use as variáveis `--gf-*` (superfície, tinta, borda, trilho) em vez de cores fixas, para o modo escuro funcionar.

Ingestão (T012, ADR 0008): fonte nova = implementação de `ConectorDeFonte` (só busca e devolve o bruto; timeout, novas tentativas, limite e gravação são da ingestão). Quem consome coletas implementa `ProcessadorDeColeta` (nome estável; roda uma vez por evento, na transação do clube). Eventos no RabbitMQ com tipo por nome estável (`coleta.concluida`, `coleta.falhou`, `coleta.conflito`); as filas de falhas e conflitos são lidas pelos alertas. Nos testes, `ConectorProgramavel` (código `teste`) e `ColetaServico.executarCiclo()`: o agendador fica desligado no perfil `test`.

Carga e minutos (T016, `docs/09-carga-de-treino.md`): minutos jogados são calculados na consulta por `Minutagem.calcular` (escalação + substituições + vermelhos com minuto), nunca gravados. Outros módulos (fadiga, T017) leem pelo `PainelDeCargaServico` ou pelas portas `CargasDeTreino` e `PartidasParaMinutos`. Lançamento é upsert por atleta, data e sessão. Padrões em `gf.carga.*`.

Fadiga (T017, ADR 0009, `docs/10-fadiga.md`): `MotorDeFadiga` é puro e calcula na consulta (nunca grava). Regras por clube em `regra_fadiga`; sem regras salvas vale `gf.fadiga.sugestao`, sempre marcada como "não revisada pela preparação física". Nunca devolva um nível sem motivo nem chute nível sem dado: use `NAO_CALCULADO`. O `MonitorDeFadiga` grava o último nível (`fadiga_atleta`) e publica `FadigaAlterada` quando muda (depois de carga, minutos e regras, e a cada `gf.fadiga.monitor.intervalo`); no perfil `test` o agendador fica desligado e os testes chamam `reavaliar` direto.

Formações do campo tático (T009) ficam em `backend/src/main/resources/tatica/formacoes.json`: formação nova entra só no arquivo, sem código.

Campo tático avançado (T034, `docs/12-campo-tatico.md`): a partida aceita as versões A e B, e só a `principal` é a do jogo. Consulta nova em `escalacao` por SQL filtra `principal`, senão conta em dobro (minutos, fadiga, cruzamento). `Escalacoes.daPartida` já filtra. Coordenadas sempre em % do campo, como nas vagas. Contas de coordenada e seta ficam em `desenho.ts` (puro), usado pela tela e pela imagem. A imagem exportada não leva status, cartões nem fadiga. Gesto novo: teste com toque real (CDP), como em `e2e/campo-avancado.spec.ts`.

Convenções: novos endpoints protegidos entram na matriz `MatrizDePerfisIT`. Testes de integração terminam em `IT` (rodam no `verify`, via Failsafe); unitários terminam em `Test`. Pacotes por módulo com `dominio`, `aplicacao` e `adaptadores` (ver `backend/src/main/java/br/com/gestaofutebol/package-info.java`).
