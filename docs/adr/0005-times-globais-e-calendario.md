# ADR 0005 · Times globais, carga inicial da Série A e B e calendário por clube

- **Data:** 2026-12-07
- **Status:** aceita

## Contexto

A T006 pedia validar o desenho "Time global + Clube" (`docs/02-modelo-de-dados.md`) agora que os adversários entram no sistema. O produto também pediu que os times da Série A e B já viessem cadastrados, para o usuário escolher numa lista em vez de digitar.

Perguntas a responder:

- Times de adversários são de cada clube ou compartilhados?
- Quem pode criar e corrigir times?
- Competições e partidas são da plataforma ou de cada clube?

## Opções consideradas

1. Times por clube (com `clube_id`). Isolamento simples, mas cada clube cadastraria os mesmos 40 times, e cruzar dados de adversário entre clubes (fase 2 e 3) exigiria deduplicar nomes.
2. Times globais editáveis por qualquer clube. Uma lista só, mas um clube poderia renomear o time de outro clube ou de um adversário de todos.
3. Times globais, criados por qualquer editor do calendário e imutáveis pela API. Competições, rodadas e partidas por clube.

## Decisão

Opção 3.

- **`time_futebol` continua global**, sem `clube_id`. O `Clube` referencia um `Time` (um clube por time), e as partidas usam times como mandante e visitante.
- **Carga inicial.** A migração V5 traz os 40 times da Série A e B de 2026 (nome e sigla). Ela pode ser repetida sem duplicar (`ON CONFLICT (nome_busca) DO NOTHING`). Novos times de temporadas seguintes entram por migração.
- **Nome único** por forma normalizada (`nome_busca`: sem acento, minúsculas, espaços simples). Cadastrar "sao paulo" quando "São Paulo" já existe responde 409.
- **Imutáveis pela API.** GESTOR e COMISSAO_TECNICA criam times (`POST /api/v1/times`), mas não editam nem apagam. Uma correção de nome entra por migração. Assim nenhum clube altera o que os outros veem.
- **Competição, Rodada e Partida são por clube** (RLS, ADR 0003). Cada clube lança o seu calendário. A partida pode envolver dois times quaisquer, inclusive sem o time do clube, o que a T011 (tabela do campeonato) vai usar.
- **Mesmo clube garantido no banco** por FKs compostas: a rodada pertence à competição do mesmo clube, e a partida à rodada e à competição do mesmo clube.
- **`PartidaEncerrada` uma vez só.** A partida guarda `encerramento_publicado`. O evento sai no primeiro encerramento e não se repete em correções de placar nem ao reabrir e encerrar de novo. O evento é publicado em memória (`ApplicationEventPublisher`). Por ora, o ouvinte só registra em log, depois do commit.
- **Lançamento manual.** "Gerar partidas" ficou como lançamento manual, uma a uma. A geração automática da tabela da competição não entra na fase 1 (fase 2: coleta automática).

## Consequências

- Uma lista única de times permite, nas fases 2 e 3, cruzar dados do mesmo adversário entre clubes sem deduplicação.
- Um nome criado com erro por um clube fica visível a todos até uma migração corrigir. O risco é baixo, porque a lista já vem com os 40 times principais e o cadastro é restrito a GESTOR e COMISSAO_TECNICA.
- Duas partidas iguais lançadas por clubes diferentes são registros separados. A fonte oficial e única de resultados chega com a coleta automática (fase 2).
- Se um dia um clube precisar de apelidos próprios para times, isso entra como tabela por clube que aponte para o time global, sem mudar este desenho.
