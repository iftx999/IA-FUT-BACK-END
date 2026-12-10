# T019 · Painel de saúde das fontes

- **Fase:** 2
- **Depende de:** T012, T014
- **Status:** em andamento (falta o CI verde)

## Contexto

O ANALISTA precisa saber quando uma fonte parou, quando um dado está em conflito e o que ainda precisa de revisão manual.

## Objetivo

Painel de observabilidade da coleta para o ANALISTA.

## Escopo

- Tela do ANALISTA com, por fonte: status (ativa, com falha, desativada), última coleta com sucesso, taxa de falha recente e próxima coleta agendada.
- Lista de itens para revisão: nomes ambíguos da reconciliação (T013), conflitos de fontes e divergências com a tabela oficial (T015).
- Ações: reexecutar uma coleta, pausar ou ativar uma fonte, resolver um item de revisão (escolhendo a ligação correta).
- Métricas e logs estruturados da ingestão (tempo, volume e erros por fonte), com identificador de correlação, expostos para monitoramento.
- Histórico das ações do analista (quem resolveu o quê).

## Fora de escopo

- Cadastro de novas fontes pelo usuário (T020).

## Critérios de aceite

- [x] O painel mostra o estado real de cada fonte configurada.
- [x] Reexecutar uma coleta funciona e aparece no histórico.
- [x] Resolver um nome ambíguo cria a equivalência e libera o dado.
- [x] Ações do analista ficam registradas com usuário e data.
- [x] Só ANALISTA e GESTOR acessam o painel.

## Testes

- Integração: estado de fonte após sucesso e falha, reexecução, resolução de revisão e permissões.

## Definição de pronto

Critérios marcados e gate da fase 2 verificado: todo dado externo com fonte e confiança.

## Notas da implementação (2026-12-08)

- Back (módulo `ingestao`):
  - migração V19:
    - `coleta_bruta` ganha `reexecucao_de` e `tamanho_bytes`;
    - a janela única vale só para a coleta agendada, e a reexecução é uma coleta nova ligada à original;
    - novas tabelas `conflito_em_revisao` e `acao_na_coleta`, com RLS.
  - Domínio: `SaudeDaFonte` (status ATIVA, COM_FALHA ou DESATIVADA) e `PlanoDeColetas.proxima`.
  - `PainelDeFontes` (ANALISTA e GESTOR): saúde, reexecução, pausar/ativar, conflitos e histórico.
  - Conflitos chegam pela fila `gf.ingestao.conflitos.revisao`, ligada a `coleta.conflito` ao lado da fila dos alertas, e são deduplicados por partida, dado e valores.
  - `RevisaoDeNomes` registra ligar e ignorar nome no histórico (`RegistroDeAcoes`).
  - Métricas Micrometer:
    - `gf.ingestao.coleta` (tempo, com tags conector e resultado);
    - `gf.ingestao.coleta.bytes`;
    - em `/actuator/metrics`, só para o GESTOR.
  - Logs da coleta estruturados, com `correlationId` `coleta-<id>`.
- Endpoints:
  - `GET /painel-de-fontes`;
  - `GET /painel-de-fontes/historico`;
  - `PUT /fontes/{id}/situacao`;
  - `POST /coletas/{id}/reexecutar` (202);
  - `GET /conflitos`;
  - `POST /conflitos/{id}/resolver`.
- Front: tela `/fontes` ("Saúde das fontes"):
  - cartão por fonte, com coletas recentes e o botão "Coletar de novo";
  - "Para revisar", com conflitos resolvidos na própria tela e os nomes com atalho para `/importacao`;
  - histórico.
- Testes:
  - unitários: `SaudeDaFonteTest` e `PlanoDeColetasTest` (próxima coleta);
  - integração:
    - `PainelDeFontesIT`: sucesso e falha, reexecução no histórico, pausar e ativar, conflito deduplicado e resolvido, perfis, outro clube, métricas;
    - `ImportacaoIT`: ligar nome no histórico;
    - `MatrizDePerfisIT`;
  - front: `saude-das-fontes.spec`, `rotulos.spec`.
- Decisões assumidas (configuráveis ou fáceis de mudar; validar com o analista):
  - "Recente" são os últimos 7 dias (`gf.ingestao.painel.janela-recente`).
  - Status COM_FALHA = a última coleta terminada falhou. Uma falha antiga não marca a fonte se a coleta seguinte deu certo.
  - Resolver um conflito registra a decisão (valor escolhido, quem e quando). Aplicar o valor no dado é trabalho da T015/T023.
  - As métricas ficam expostas só ao GESTOR. A lista do actuator é configurável em `ACTUATOR_EXPOSICAO`.
  - No perfil de teste, o limite de requisições do conector falso foi aberto, para os testes não esperarem a vaga real.
- Com a T015, as divergências com a tabela oficial entraram na aba "Tabela" do "Para revisar".
