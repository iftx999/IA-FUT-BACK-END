# T007 · Cartões e suspensão

- **Fase:** 1
- **Depende de:** T005, T006
- **Status:** em andamento

## Contexto

Controle de cartões amarelos e vermelhos, aviso de pendurado e suspensão. É a primeira regra de negócio de verdade e define o padrão para as próximas.

## Objetivo

Registrar cartões por partida, calcular acúmulo, pendurados e suspensões, e refletir isso no status do atleta.

## Escopo

- Entidade Cartão (tipo: AMARELO ou VERMELHO, minuto, atleta, partida).
- Regras no domínio, em classes puras e **configuráveis por competição** (o regulamento muda por competição e temporada):
  - número de amarelos acumulados que gera suspensão (padrão: 3);
  - jogos de suspensão por vermelho direto;
  - quando o acúmulo de amarelos zera, se o regulamento prevê (deixar como parâmetro, sem valor fixo no código).
- Atleta PENDURADO quando estiver a um amarelo da suspensão. Atleta SUSPENSO quando cumprir a regra de suspensão e ainda não tiver cumprido o jogo.
- Integrar ao serviço único de status do atleta (T005).
- API e tela de Disciplina: cartões por atleta, lista de pendurados e suspensos, histórico.
- Lançamento de cartão por GESTOR e COMISSAO_TECNICA, ligado à partida.
- Ao lançar o resultado de uma partida ENCERRADA, a suspensão é considerada cumprida para o jogo seguinte.

## Fora de escopo

- Cartões de adversários vindos de fonte externa (fases 2 e 3), recurso ao STJD, notificações (T010).

## Critérios de aceite

- [x] Registrar o amarelo que leva o atleta ao limite o marca como SUSPENSO. Um amarelo antes do limite o marca como PENDURADO.
- [x] Vermelho gera a suspensão configurada para a competição.
- [x] Mudar o parâmetro da competição muda o resultado sem alterar código.
- [x] A suspensão é cumprida e removida após o jogo seguinte do clube.
- [x] Tela de Disciplina lista pendurados e suspensos corretamente.
- [x] Cartão só pode ser lançado em partida e atleta do mesmo clube.

## Notas de implementação

- Regras confirmadas pelo produto em 2026-12-07: padrão de 3 amarelos e 1 jogo por vermelho; dois amarelos na mesma partida contam como expulsão e não entram no acúmulo; o acúmulo zera ao cumprir a suspensão e, se a competição configurar, numa rodada definida (`zerarAmarelosNaRodada`).
- Back-end pronto (migração V6, módulo `disciplina`, `CalculadoraDisciplinar` pura, status do atleta via a porta `ConsultaDisciplinar`, API `/api/v1/disciplina`, `/partidas/{id}/cartoes`, `/atletas/{id}/cartoes` e `DELETE /cartoes/{id}`). Testes unitários e `DisciplinaIT` passando.
- Para o status, contam as competições da temporada atual em diante (premissa a documentar em `docs/08-regras-disciplinares.md`).
- Front pronto (2026-12-07): tela `/disciplina` (resumo, pendurados, suspensos, filtro por competição), cartões no detalhe da partida (lançar e remover), histórico no detalhe do atleta e regulamento no cadastro de competição. Corrigido de quebra: editar uma competição pelo front voltava o regulamento ao padrão, porque os campos não eram enviados.
- Regras documentadas em `docs/08-regras-disciplinares.md`. `npm run verify` e `./mvnw verify` passando.
- Pendente: só a execução no CI (depende do repositório remoto, como na T001).

## Testes

- Unitários do domínio com tabela de casos: 0, 1, 2, 3 amarelos, vermelho direto, dois amarelos na mesma partida, parâmetros diferentes.
- Integração: lançamento, status do atleta, cumprimento da suspensão e permissões.

## Definição de pronto

Critérios marcados, regras documentadas em `docs/` e nenhuma regra de cartão fora do domínio.
