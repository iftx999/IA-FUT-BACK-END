# Cenários da tabela (T033)

Mostra, na tela da classificação, onde o clube ainda pode terminar, a situação de cada zona e o que muda com os próximos jogos. **Só há certezas matemáticas.** O sistema não tem modelo de probabilidade validado, então não mostra nenhuma.

## O que aparece

| Saída | Significado |
|---|---|
| Posição final | Da melhor à pior posição que ainda cabe. |
| Já garantido | Nenhum resultado tira a meta do clube. |
| Ainda possível | Existe um conjunto de resultados em que dá certo e outro em que não dá. |
| Já impossível | Nenhum resultado leva à meta. |
| Sem conclusão | O cálculo parou no limite antes de provar. Nunca é tratado como certeza. |
| Garante com N pontos | Com N ou mais, a meta está garantida. |
| Impossível com menos de N | Abaixo de N, não há como. |

As metas saem das zonas da competição (T011). Zona boa: terminar nela ou acima. Zona de cor "Perigo": terminar acima dela.

Os próximos jogos são os três resultados do próximo e, se houver outro, vencer ou perder os dois seguintes. Jogo adiado, sem data nova, vai para o fim da fila.

## Como é calculado

`SimulacaoDaTabela`, no domínio do calendário, é determinística: a mesma tabela dá sempre a mesma resposta.

1. **O clube.** No melhor caso ele vence todos os jogos que não foram fixados; no pior, perde. Somar mais pontos nunca piora a posição dele.
2. **Os outros times.** Os jogos entre eles são distribuídos por busca com retrocesso. Quem já passou do clube, ou não o alcança mais, não precisa ser testado: seus jogos são decididos a favor do caso buscado.
3. **Poucos jogos com confronto direto.** Com esse critério no desempate, o atalho do item 2 não vale. Com até 10 jogos relevantes, todas as combinações são testadas. Com mais, o confronto direto só é conferido nos exemplos encontrados, e o que não fechar sai "sem conclusão".
4. **Empate em pontos.** Segue a ordem de desempate da competição. O placar dos jogos que faltam é livre, então saldo e gols só decidem quando nenhum placar os muda. Empate em todos os critérios não garante nem elimina ninguém: cartões e sorteio não são calculados.
5. **Conferência.** Todo exemplo encontrado vira placares e passa pela mesma `Classificacao` que monta a tabela.
6. **Limite.** Cada busca tem 20.000 passos (`gf.classificacao.cenario.maximo-de-passos`). Se parar antes, só vale o que está provado.

**Pontos que garantem ou eliminam.** Com até 5 jogos do clube por fazer, todas as combinações dele são testadas. Com mais, a conta supõe o pior dos confrontos diretos: o número é seguro, mas pode existir um total menor que também baste.

## Quando não há cálculo

- **Calendário incompleto.** Faltando jogos, "garantido" seria falso. O sistema só calcula se todos os times têm o mesmo número de jogos e eles fecham turno único ou turno e returno. Em outro formato, o usuário confirma que não falta jogo, e o aviso continua na tela.
- **Clube sem jogos** na competição.
- **Mata-mata**, que não tem tabela.

## Explicação em linguagem simples

Sai só a pedido (gestor, comissão técnica e analista), porque usa o LLM. O modelo recebe apenas as frases do cálculo (`TextoDoCenario`), pelo prompt `explicar-cenario`. O serviço de IA e o back-end conferem a resposta com a mesma regra:

- todo parágrafo cita frases do cálculo;
- todo número, em algarismos ou por extenso, está nas frases citadas;
- "garantido" e "impossível" só com uma frase que afirme isso, ou junto dos pontos que ela exige;
- nada de probabilidade.

Texto que não passa é descartado, e o cálculo continua na tela. O último texto de cada cálculo fica em memória para não ser pago de novo.

**Limite da conferência:** ela compara números e palavras de certeza, não o sentido da frase. O texto pode citar uma frase certa e interpretá-la mal. Por isso a tela mostra o cálculo antes e as frases de origem junto.

## Limites

- Perda de pontos por punição não existe no sistema e não entra na conta.
- Os critérios e as zonas valem como cadastrados. Zona que muda com o campeão de outra competição precisa ser ajustada à mão.

## Testes

`SimulacaoDaTabelaTest` tem campeonatos curtos resolvidos à mão e compara o motor com todos os resultados possíveis, um a um, em campeonatos sorteados. `CenarioDaTabelaTest` cobre metas, frases e validação; `CenarioDaTabelaIT`, a API. O golden set está em `ia-service/golden/explicar-cenario/`.
