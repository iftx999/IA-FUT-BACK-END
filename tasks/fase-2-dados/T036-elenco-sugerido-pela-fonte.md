# T036 · Elenco sugerido pela fonte

- **Fase:** 2
- **Depende de:** T035, T005
- **Status:** concluída (falta o CI verde)

## Contexto

Com a equipe vinculada (T035), a fonte conhece o elenco atual: nome, número, posição geral e, por temporada, a data de nascimento. O gate da fase 1 exige elenco validado pelo clube. Por isso o que vem da fonte é sugestão, nunca cadastro automático.

## Objetivo

O gestor vê o elenco da fonte e adiciona cada atleta ao elenco do clube com um clique, confirmando a posição e a data de nascimento.

## Escopo

- Listar o elenco da equipe vinculada:
  - nome, número e posição geral;
  - data de nascimento, quando a fonte tem;
  - se o atleta já está no elenco.
- Adicionar um atleta:
  - cria o atleta (T005) com a posição e a data confirmadas pelo gestor;
  - liga o id da fonte ao atleta nas fontes `api-football` do clube, para que cartões futuros entrem sem revisão de nome.
- A posição detalhada nunca é deduzida da posição geral, exceto goleiro.
- Data ausente na fonte: o gestor informa.
- Respostas do catálogo ficam em cache (`gf.conectores.api-football.cache-do-catalogo`) para poupar o limite diário.

## Fora de escopo

- Contrato, consentimento e dado médico: continuam só no sistema.
- Foto do atleta.
- Remover do elenco quem saiu da equipe na fonte.

## Critérios de aceite

- [x] O elenco da fonte aparece com nome, número, posição geral e data de nascimento quando há.
- [x] Adicionar cria o atleta com a posição e a data confirmadas e marca a linha como "no elenco".
- [x] Um cartão importado depois para esse atleta entra sem passar pela revisão de nomes.
- [x] Só o GESTOR adiciona.

## Testes

- Unitários: leitura do elenco e das datas (respostas reais gravadas).
- Integração: adicionar atleta e importar um cartão dele sem revisão; permissões.
- Front: specs da lista.

## Notas de implementação

- Porta `CatalogoDaFonte` ganhou `elenco(equipeId)` (`/players/squads`, o elenco atual) e `nascimentos(equipeId, temporada)` (`/players`, paginado). Resposta recusada pelo plano (temporada fora, página além da 3ª) vira `aviso`, fica em cache e não derruba a lista; falha de rede ou do servidor continua 502.
- Domínio puro `SugestaoDeElenco` monta as linhas; `PosicaoGeral.posicaoDefinida()` só define goleiro.
- Caso de uso `ElencoPelaFonte`. Endpoints: `GET /clube-pela-fonte/elenco?temporada=` (GESTOR e ANALISTA), `POST /clube-pela-fonte/elenco/{id}/adicionar` e `/ligar` (GESTOR). O nome vem sempre da fonte, nunca da requisição. Sem vínculo: 409 com o caminho para "Montar pela fonte".
- Acréscimo ao escopo: **ligar** a um atleta que já estava no elenco com nome idêntico (homônimo), para clubes que cadastraram o elenco à mão na fase 1 não duplicarem atletas. Mesma ligação do adicionar.
- `LigacoesDoGestor` (extraído do `ClubePelaFonte`) grava a equivalência como escolha do gestor; uma pendente na revisão é resolvida.
- Respostas reais gravadas em `src/test/resources/api-football/elenco` (dez/2026). O elenco atual não tem mais o Tinga, dono do cartão gravado de 2024; o `ElencoPelaFonteIT` serve o elenco com ele de volta.
- Tela `/elenco/fonte` (botão "Elenco pela fonte" na tela Elenco e link no fim de "Montar pela fonte").

## Definição de pronto

Critérios marcados, testes passando no CI, OpenAPI atualizado, documentação ajustada.
