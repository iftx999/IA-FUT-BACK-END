# ADR 0014 · Selos e validação do relatório do adversário

- **Data:** 2026-12-09
- **Status:** proposta (falta a comissão técnica confirmar a regra dos selos)

## Contexto

A T025 exige selo e fonte em cada afirmação do relatório e que nada seja publicado se o texto do LLM não bater com o dossiê. O relatório mistura três tipos de dado: métricas calculadas das partidas (T024), fatos verificados das fontes (T023) e o status do próprio elenco. Só os fatos já tinham selo (`SeloDoRelatorio`).

## Opções consideradas

1. O LLM escolhe o selo de cada frase: simples, mas o selo deixa de ser verificável.
2. O sistema dá o selo a cada item do dossiê e a afirmação herda o mais fraco dos itens que cita: verificável e determinístico.
3. Validar só no serviço de IA: menos código, mas o back-end publicaria sem conferir a resposta de outro processo.

## Decisão

Opção 2 para os selos e validação nas duas pontas:

- **Fato verificado:** o selo da T023 (`SeloDoRelatorio.de`).
- **Métrica de partidas** (forma e desempenho): o mais fraco entre os resultados usados. Cada partida vale o melhor selo entre os fatos de resultado dela; partida sem fato (lançada à mão) é **não confirmado**.
- **Formação citada:** o mais fraco entre os fatos que a citaram.
- **Status do próprio elenco:** **confirmado oficial**, porque é o registro do clube.
- **Afirmação:** o selo mais fraco entre os itens que ela cita.
- **Validação:** o serviço de IA valida e pede nova tentativa ao modelo. O back-end (`ValidacaoDoRelatorio`) confere de novo antes de gravar. Parágrafo sem citação é removido; citação inexistente, número fora dos itens citados ou seção fora do plano recusam o relatório inteiro.
- **"Sem dado":** frases fixas escritas pelo sistema (`MontagemDoRelatorio`). O LLM não escreve sobre o que não está no dossiê.

## Consequências

- Com as regras de confiança atuais (só fonte `OFICIAL` gera `OFICIAL`, T014), resultados vindos da API esportiva saem como **não confirmado** até que outra fonte independente os confirme. A comissão pode achar isso rígido. Se o clube decidir que a API contratada vale como oficial para resultados, a mudança fica na atribuição de confiança, não no relatório.
- A regra de números é literal: o LLM precisa repetir o número como está no item ("1,43"). Paráfrase numérica ("cerca de um gol e meio") não é detectada como número, e por isso o prompt proíbe estimativas.
- Dois validadores (Python e Java) com a mesma regra de números. A regra é coberta por teste nos dois lados (`test_tarefas.py` e `ValidacaoDoRelatorioTest`).
