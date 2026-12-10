# T035 · Clube a partir da fonte: competições e calendário

- **Fase:** 2
- **Depende de:** T013, T015, T019
- **Status:** concluída

## Contexto

Hoje, para um clube receber dados da API-Football (ADR 0011), alguém precisa:

- cadastrar a competição;
- criar a fonte com a liga na URL;
- lançar um jogo para disparar a primeira coleta;
- ligar a competição na revisão de nomes.

O gestor quer escolher a equipe uma vez e ver o calendário montado. Referências: `docs/03-coleta-e-verificacao.md` e T013.

## Objetivo

O gestor escolhe a equipe e a temporada na fonte e os campeonatos que quer acompanhar. O sistema cria as competições e as fontes, e a primeira coleta traz o calendário completo, sem passar pela revisão de nomes do que o gestor já escolheu.

## Escopo

- Buscar equipes na fonte pelo nome. A lista mostra país e homônimos (sub-20, feminino, outros países); a escolha é sempre do gestor.
- Listar os campeonatos da equipe na temporada.
  - Marcar como importáveis só os de rodadas numeradas (pontos corridos).
  - Os demais (copas e fases de mata-mata) aparecem com o motivo, sem importar.
- Vincular, para cada campeonato escolhido:
  - competição do clube (pontos corridos), reaproveitando a de mesmo nome e temporada;
  - fonte `api-football` com a liga e a temporada na URL;
  - equivalências da competição e da equipe com o time do clube, como escolha do gestor;
  - o jogo do clube mais próximo de hoje, com adversário de nome idêntico no cadastro, lançado para disparar a primeira coleta, que roda na hora.
- Repetir o vínculo não duplica competição, fonte nem jogo.
- Configurável: horários de coleta e peso de confiança das fontes criadas (`gf.clube-pela-fonte.*`).
- Tela do gestor, "Montar pela fonte", em três passos: equipe, temporada e campeonatos, resultado.

## Fora de escopo

- Copas e fases de mata-mata (o formato padrão só tem rodada numerada).
- Criar times que não estão no cadastro: continua por migração (ADR 0005). A equipe do clube precisa estar no cadastro.
- Elenco (T036).
- Trocar o time do clube ou o nome do clube.

## Critérios de aceite

- [x] Buscar "Fortaleza" lista o Fortaleza EC (Brasil) e os homônimos, com o país.
- [x] Os campeonatos da equipe na temporada aparecem; os de mata-mata vêm marcados como não importáveis, com o motivo.
- [x] Vincular a Série A cria a competição, a fonte e o primeiro jogo, e a coleta traz o calendário da temporada sem pedir a revisão da competição nem da equipe.
- [x] Vincular de novo não duplica nada.
- [x] Só o GESTOR vincula; ANALISTA e GESTOR consultam.

## Testes

- Unitários: leitura do catálogo da API-Football (respostas reais gravadas) e escolha do jogo inicial.
- Integração: `ClubePelaFonteIT` com o servidor local da API-Football:
  - vínculo, coleta e calendário;
  - repetição sem duplicar;
  - permissões.
- Front: specs da tela.

## Notas de implementação

- Porta `CatalogoDaFonte` (módulo `importacao`) e adaptador `CatalogoApiFootball`, que reaproveita o `ClienteApiFootball` do conector. As consultas usam cache em memória por `gf.conectores.api-football.cache-do-catalogo` (padrão 1 h), porque o plano grátis tem 100 requisições por dia.
- "Importável" exige liga do tipo League e todas as rodadas da equipe no formato `Regular Season - N`. Isso custa uma requisição a mais por liga. O Cearense, por exemplo, é League, mas tem semifinal e final, e fica de fora.
- `ClubePelaFonte.vincular` não usa uma transação única, porque a primeira coleta roda em segundo plano (`ColetaServico.coletarAgora`) e precisa ver o que foi gravado. Cada passo é idempotente: a fonte é reaproveitada pela URL, a competição pela equivalência ou pelo nome e temporada, e as equivalências pela chave.
- O jogo inicial é o do clube mais próximo de hoje cujo adversário bate pelo `Reconciliador` (nome idêntico e único). Ele é ligado como `PARTIDA` antes da coleta, e por isso a importação o reconhece em vez de duplicar. Se nenhum adversário bater, o vínculo é feito e a resposta avisa que a primeira coleta fica para quando houver um jogo do clube.
- As equivalências criadas pelo gestor ficam `LIGADA` com `resolvidaPor` igual ao gestor e `automatica = false`.
- Fonte fora do ar vira `ServicoExternoException` → 502 "Fonte externa indisponível".
- Tela em `/clube/fonte`, com acesso por um botão na tela Clube.
- Premissas configuráveis, em aberto até o clube decidir: coleta 3 h depois do início do jogo (`gf.clube-pela-fonte.antecedencias-min = -180`) e peso de confiança 0,9 (`gf.clube-pela-fonte.peso-de-confianca`).

## Definição de pronto

Critérios marcados, testes passando no CI, OpenAPI atualizado, documentação ajustada.
