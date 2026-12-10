# T033 · Cenários da tabela do campeonato

- **Fase:** 4
- **Depende de:** T015
- **Status:** concluída (falta o CI verde e a rodada do golden set com o LLM real)

## Contexto

Cenários do tipo "o que o time precisa para subir ou fugir do rebaixamento". Eles saem de uma **simulação calculada pelo sistema**, e o LLM só explica o resultado.

## Objetivo

Mostrar o que cada resultado nas próximas rodadas significa para a posição final do clube.

## Escopo

- Motor de simulação no domínio, determinístico para os casos que dá para resolver exatamente (por exemplo, "se vencer os dois próximos jogos, chega a X pontos") e por enumeração ou amostragem para os demais, deixando explícito o método usado.
- Considerar o regulamento da competição: critérios de desempate e zonas configuradas na T011.
- Saídas: pontos necessários para uma zona, resultados que garantem ou eliminam uma meta, e a situação matemática ("já garantido", "ainda possível", "já impossível").
- Probabilidades, se exibidas, deixam claro o modelo usado e que são estimativas. Sem apresentar como certeza. Se não houver modelo de probabilidade validado, mostrar só o que é matematicamente certo.
- O LLM recebe os resultados da simulação e escreve a explicação em linguagem simples, citando os números. Número fora da simulação é rejeitado na validação.
- Tela dentro da tabela do campeonato com o cenário do clube.

## Fora de escopo

- Previsão de resultado de jogos, apostas.

## Critérios de aceite

- [x] Casos conhecidos (campeonato de teste) dão a situação matemática correta.
- [x] Mudar o critério de desempate muda o resultado do cenário.
- [x] A explicação do LLM só contém números presentes na simulação.
- [x] Estimativas são rotuladas como tal e o método fica visível.

## Testes

- Unitários da simulação com campeonatos curtos resolvidos à mão.
- Validação da explicação contra os resultados.

## Definição de pronto

Critérios marcados e método de simulação documentado em `docs/`.

## Notas da implementação

- Método, limites e regras da explicação em `docs/11-cenarios-da-tabela.md`.
- `SimulacaoDaTabela` calcula; `CenarioServico` junta os dados das partidas gravadas. Nada é gravado em banco.
- **Estimativas:** não há nenhuma. Sem modelo de probabilidade validado, a tela mostra só o que é certo, diz isso e mostra o método.
- **Calendário incompleto** não gera cálculo, salvo se o usuário confirmar que não falta jogo.
- **Limite:** a validação da explicação confere números e palavras de certeza, não o sentido. Com o LLM real segue sem teste (ADR 0013).
- Testes: `SimulacaoDaTabelaTest` (inclui força bruta), `CenarioDaTabelaTest`, `CenarioDaTabelaIT`, `test_cenario.py`, golden `explicar-cenario`, `cenario.spec` e `e2e/cenario.spec.ts`.
