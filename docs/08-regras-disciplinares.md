# 08 · Regras disciplinares (cartões e suspensão)

Regras confirmadas pelo produto em 2026-12-07 (T007). O cálculo fica todo no domínio, em `CalculadoraDisciplinar` (`backend/.../disciplina/dominio`), classe pura e testada por tabela de casos em `CalculadoraDisciplinarTest`. Nada aqui é guardado como estado: a situação de cada atleta é recalculada a partir dos cartões, dos jogos do clube e do regulamento da competição. Por isso, mudar o regulamento ou lançar um resultado muda a situação na hora.

## Regulamento por competição

Cada competição tem o seu regulamento disciplinar, editável na tela de Competições (GESTOR e COMISSAO_TECNICA).

| Parâmetro | Padrão de uma competição nova | Limites |
|---|---|---|
| `amarelosParaSuspensao`: amarelos acumulados que geram um jogo de suspensão | 3 | 1 a 20 |
| `jogosPorVermelho`: jogos de suspensão por expulsão | 1 | 0 a 20 |
| `zerarAmarelosNaRodada`: rodada a partir da qual a contagem recomeça | nenhuma | 1 ou mais |

O padrão vem de `RegulamentoDisciplinar.PADRAO` e só vale para competições novas ou campos omitidos na API. O valor que conta é sempre o salvo na competição: o clube confere no regulamento oficial (CBF, federação) de cada competição e temporada.

## Regras

1. Cada amarelo **isolado** na partida soma ao acúmulo da competição.
2. Ao chegar ao limite (`amarelosParaSuspensao`), o atleta recebe um jogo de suspensão e o acúmulo volta a zero.
3. Expulsão gera `jogosPorVermelho` jogos de suspensão. Conta como expulsão:
   - vermelho direto;
   - dois amarelos na mesma partida. Esses dois amarelos **não** entram no acúmulo.
4. Um amarelo seguido de vermelho direto na mesma partida: o amarelo entra no acúmulo e o vermelho gera a suspensão.
5. Depois da expulsão o atleta não recebe mais cartões na partida, e não há terceiro amarelo (o back recusa).
6. A suspensão é cumprida em cada jogo seguinte **do clube na mesma competição** que for marcado como ENCERRADO. Jogo agendado, em andamento ou adiado não cumpre suspensão.
7. Se a competição define `zerarAmarelosNaRodada`, o acúmulo volta a zero no primeiro jogo do clube a partir dessa rodada (por exemplo, na mudança de fase). Suspensão pendente não é apagada.
8. Estados:
   - **SUSPENSO**: há jogos de suspensão a cumprir;
   - **PENDURADO**: sem suspensão pendente e a um amarelo do limite (só quando o limite é maior que 1);
   - **REGULAR**: os demais.

## Status do atleta

O status único do atleta (T005) recebe a condição disciplinar pela porta `ConsultaDisciplinar`. Entram as competições **da temporada atual em diante** (ano de `Calendario.hoje()`, fuso America/Sao_Paulo). Se o atleta está suspenso em qualquer uma delas, o status é SUSPENSO; senão, se está pendurado em alguma, PENDURADO.

Suspensão de temporada passada não tira o atleta do jogo. Premissa adotada na T007; se o produto quiser carregar suspensão entre temporadas, isso vira um parâmetro novo.

## Lançamento

- Só GESTOR e COMISSAO_TECNICA lançam e removem cartões, no detalhe da partida.
- A partida tem de ser do clube (o time do clube é mandante ou visitante) e estar EM_ANDAMENTO ou ENCERRADA.
- O atleta tem de ser do clube e estar ativo. O minuto é opcional (0 a 150).
- Cartão lançado por engano é removido. A situação é recalculada.

## Fora de escopo nesta fase

Cartões de adversários vindos de fonte externa (fases 2 e 3), efeito suspensivo ou recurso no STJD, suspensões que passam de uma competição para outra e notificações (T010).
