# ADR 0009 · Fadiga por regras configuráveis e sugestão inicial

- **Data:** 2026-12-08
- **Status:** proposta. Falta a revisão dos limites com a preparação física (definição de pronto da T017).

## Contexto

A T017 pede um nível de fadiga (baixa, média, alta) com motivo legível, por regras transparentes e configuráveis por clube, sem valores fixos no código. Os limites padrão devem ser definidos com a preparação física. Até essa conversa acontecer, o sistema precisa de um ponto de partida que não pareça verdade estabelecida.

## Opções consideradas

1. **Começar sem regras.** Sem regras, tudo fica "não calculado" até o clube configurar. É honesto, mas a tela fica vazia e a preparação física começa de uma página em branco.
2. **Sugestão no código.** Valores em constantes Java. Contraria a regra do projeto, que proíbe valores fixos no código.
3. **Sugestão na configuração, marcada como não revisada.** Os valores ficam em `gf.fadiga.sugestao` (`application.yml`), e o clube que não salvou regras usa essa sugestão. API, campo tático e tela de regras avisam que as regras não foram revisadas pela preparação física. Ao salvar, as regras passam a ser do clube.

## Decisão

Opção 3.

- Há quatro fatores, cada um com limite e nível por regra (média ou alta):
  - minutos jogados na janela;
  - jogos na janela;
  - intervalo curto desde o último jogo (dispara quando é menor que o mínimo);
  - carga de treino na janela.
- Pode haver várias regras do mesmo fator, por exemplo uma média e uma alta.
- Vale o maior nível disparado. As regras desse nível viram os motivos, uma por fator e janela (a de limite mais alto), para o aviso não repetir o mesmo indicador. Sem disparo, a fadiga é baixa, e o motivo lista os indicadores.
- **Não calculado** em vez de chute. A fadiga fica "não calculada" quando:
  - não há regra ativa;
  - o atleta não tem treino nem jogo no alcance das regras;
  - ou nenhuma regra dispara e falta dado para afirmar "baixa": há partida encerrada sem escalação, ou o clube não lançou carga na janela.

  Dado incompleto não impede um disparo, porque o indicador só pode aumentar, mas vira uma pendência ("pode estar subestimada").
- O motor (`MotorDeFadiga`) é uma classe pura. A fadiga é calculada na consulta e nunca gravada. Mudar um limite muda o nível na hora.

Sugestão inicial (a validar):

| Regra | Valor | De onde veio |
|---|---|---|
| Minutos jogados em 7 dias | 180 = média; 270 = alta | Dois e três jogos completos na semana |
| Jogos em 7 dias | 3 = alta | Calendário congestionado (três jogos na semana) |
| Intervalo desde o último jogo | menor que 3 dias = média | Referência comum de 72 h de recuperação entre jogos |
| Carga de treino em 7 dias | sem limite, inativa | A unidade de carga é do clube (ex.: PSE × minutos); só a preparação física pode definir |

## Consequências

- Até a revisão, todo nível exibido traz a marca de regras sugeridas.
- Ao revisar os limites, registre aqui a data, quem revisou e os valores adotados, e mude o status para aceita.
- A data avaliada padrão é hoje. O campo tático avalia na data do jogo; jogo encerrado mostra a fadiga de hoje.
- Um modelo preditivo e o GPS (T032) entram depois, sem mudar o contrato: entram como novos fatores ou como outra fonte de minutos e carga.
- Alertas de fadiga ficam para a T018, que lerá o mesmo `FadigaServico`.
