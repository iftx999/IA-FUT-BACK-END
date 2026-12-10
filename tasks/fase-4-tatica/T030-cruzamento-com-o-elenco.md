# T030 · Cruzamento com o seu elenco

- **Fase:** 4
- **Depende de:** T025, T029
- **Status:** concluída (falta o CI verde)

## Contexto

O relatório mostra onde os atletas do seu time têm vantagem ou desvantagem diante do adversário e que ajustes considerar. É apoio à decisão da comissão, não uma ordem.

## Objetivo

Cruzar o elenco do clube com o dossiê do adversário e apresentar vantagens, riscos e sugestões.

## Escopo

- Comparações calculadas por código: confrontos diretos por posição, disponibilidade (pendurados, lesionados e suspensos dos dois lados), fadiga do seu time e histórico de desempenho contra o estilo do adversário, quando houver dado.
- Saída estruturada com itens do tipo "vantagem", "risco" e "ponto de atenção", cada um com os fatos e métricas que o sustentam.
- O LLM redige as sugestões **apenas** em cima desses itens e cita os fatos. Sugestão sem item calculado é removida.
- Dado clínico do seu elenco nunca vai ao LLM: só status e fadiga.
- A sugestão é rotulada como apoio e a comissão pode descartá-la. Registrar o que foi descartado para melhorar a ferramenta.
- Seção "Cruzamento com o seu time" do relatório (T025) passa a usar este módulo.

## Fora de escopo

- Escalação automática, previsão de resultado.

## Critérios de aceite

- [x] O cruzamento gera itens de vantagem, risco e atenção com fatos de origem.
- [x] Sugestão sem fundamento calculado é rejeitada pela validação.
- [x] Nenhum dado clínico aparece no prompt.
- [x] A comissão consegue descartar uma sugestão e isso fica registrado.

## Testes

- Unitários do cálculo de vantagem e risco com elencos de teste.
- Golden set de sugestões com e sem fundamento.

## Definição de pronto

Critérios marcados e exemplo de relatório com cruzamento salvo em `docs/`.

## Notas da implementação

- `CalculoDoCruzamento` (puro) gera os itens com `TipoDeItem`; `CruzamentoServico` reúne os dados. Regras, decisões em aberto e limites em `docs/04-ia-adversario.md`.
- O item do relatório ganhou `tipo` (só no cruzamento). Relatório anterior à T030 não tem tipo e aparece numa lista só.
- Prompt `gerar-relatorio@v4`. Toda sugestão do cruzamento precisa citar um item do cruzamento, no serviço de IA e no back-end.
- Descarte em `sugestao_descartada` (V30), com motivo em lista fechada: sem texto livre, não há onde escrever dado clínico.
- **Premissas, ajustáveis:** amostra mínima de 3 jogos e diferença mínima de 0,25 gol por jogo; descartam gestor e comissão técnica (o analista só vê).
- **Limite:** o "estilo do adversário" é só a formação. Sem a escalação do clube salva para o jogo, os confrontos diretos saem "sem dado".
- **Golden set:** casos com e sem fundamento, no LLM simulado. Com o modelo real segue em aberto (ADR 0013).
- Testes: `CalculoDoCruzamentoTest`, `ValidacaoDoRelatorioTest`, `RelatorioDoAdversarioIT`, `test_tarefas.py`, `relatorio.spec` e o ponta a ponta `e2e/cruzamento.spec.ts`.
