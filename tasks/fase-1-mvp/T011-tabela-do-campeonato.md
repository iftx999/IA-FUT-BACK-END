# T011 · Tabela do campeonato

- **Fase:** 1
- **Depende de:** T006
- **Status:** em andamento (falta o CI verde)

## Contexto

Tela do módulo Calendário com a classificação da competição em que o clube joga (Série A ou B). A classificação é calculada a partir dos resultados das partidas gravadas. Na fase 2 ela passa a ser comparada com a fonte oficial.

## Objetivo

Exibir a tabela de classificação calculada, com destaques, zonas e filtros.

## Escopo

- Cálculo da classificação no domínio, a partir das partidas ENCERRADAS da competição: pontos, jogos, vitórias, empates, derrotas, gols pró, gols contra, saldo e últimos cinco jogos.
- Critérios de desempate configuráveis por competição, seguindo o regulamento. Ordem inicial como parâmetro editável, sem valor fixo no código.
- Zonas coloridas configuráveis por competição e temporada: título ou acesso, vagas continentais e rebaixamento. Cada zona é um intervalo de posições com nome e cor.
- Destaque do time do clube e do próximo adversário. Clicar no adversário abre a tela do confronto (por enquanto, a ficha do time).
- Filtros: geral, como mandante, como visitante e por rodada.
- Coluna de pendurados por time só para o time do clube (dados de adversário vêm de fonte externa, fase 2).
- Competição de mata-mata: mostrar as chaves em lista simples no lugar da tabela.
- Cores das zonas e do destaque seguem o tema do clube (T004), exceto cores de status.

## Fora de escopo

- Comparação com a tabela oficial, projeção de cenários, artilharia.

## Critérios de aceite

- [x] A classificação bate com um conjunto de resultados conhecido, incluindo empate em pontos desempatado por critério.
- [x] Alterar o critério de desempate da competição muda a ordem sem alterar código.
- [x] Zonas configuradas aparecem corretamente e podem mudar por temporada.
- [x] O time do clube e o próximo adversário aparecem em destaque.
- [x] Filtros de mandante, visitante e rodada recalculam a tabela.
- [x] Competição de mata-mata mostra as chaves.

## Testes

- Unitários do cálculo com tabela de casos: vitória, empate, derrota, saldo, desempate em 2 e 3 times, jogos pendentes.
- Integração: classificação por competição, filtros e isolamento por clube.

## Definição de pronto

Critérios marcados e fixture de teste com um campeonato curto completo.

## Notas da implementação

- Cálculo puro em `calendario/dominio/Classificacao` (pontos corridos) e `Chaveamento` (mata-mata). Só partidas ENCERRADAS entram; agendadas, adiadas e em andamento ficam de fora. Times sem jogo aparecem zerados.
- Desempate: critérios aplicados em ordem, de forma recursiva só entre os empatados. O confronto direto soma os pontos nos jogos entre os times empatados (2 ou mais). Se nada desempatar, a ordem é alfabética (premissa: sorteio não é calculado).
- Ordem padrão (competição sem regra própria) em `gf.classificacao.criterios-padrao`: vitórias, saldo de gols, gols pró, confronto direto. Premissa a validar: ordem do regulamento do Brasileirão. Cartões não entram porque os cartões dos adversários só chegam com a fonte externa (fase 2).
- Pontos por vitória e empate: `gf.classificacao.pontos-por-vitoria` (3) e `pontos-por-empate` (1).
- Regras por competição (e, portanto, por temporada) nas tabelas `regra_classificacao` e `zona_classificacao` (V10). Quem edita: GESTOR e COMISSAO_TECNICA, os mesmos editores do calendário. Sem regra gravada, nenhuma zona.
- Cores das zonas: PRINCIPAL, SECUNDARIA e TERCIARIA derivam da cor de destaque do tema; PERIGO é a cor fixa de status.
- Filtros: geral, mandante, visitante (o confronto direto usa a mesma base da visão) e "até a rodada".
- Pendurados: coluna só na linha do clube, contando os pendurados da competição (`GET /api/v1/disciplina`).
- Mata-mata: confrontos agrupados por fase (rodada) e por par de times, com o agregado. Ida e volta cadastradas em rodadas diferentes aparecem como fases separadas. Agregado empatado não tem vencedor (pênaltis não são registrados na fase 1).
- Ficha do time: `/calendario/times/:id?competicao=` com a linha da tabela e os jogos do time. É o lugar da futura tela do confronto.
- Fixture: `backend/src/test/resources/classificacao/campeonato-curto.json` (4 times, turno e returno), usada no `ClassificacaoTest` e no `ClassificacaoIT`.
