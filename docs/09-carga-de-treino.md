# 09 · Carga de treino e minutos jogados

Implementado na T016. É a entrada de dados da fadiga (T017). O GPS fica para a T032.

O código fica no módulo `carga` (`backend/.../carga`) e na tela `frontend/src/app/features/carga`.

## O que é guardado

| Tabela | Conteúdo | Regra |
|---|---|---|
| `carga_treino` | atleta, data, sessão do dia (1 a 3), minutos (1 a 600), carga (0 a 999999,99, duas casas), PSE (0 a 10, opcional), origem (`MANUAL` ou `CSV`) | Única por atleta, data e sessão. Relançar a mesma combinação substitui, sem duplicar. Data no futuro é recusada. |
| `minutagem_partida` | duração da partida em minutos (1 a 150, com acréscimos e prorrogação) | Opcional. Sem ela vale `gf.carga.duracao-padrao-min`. |
| `substituicao` | minuto, quem sai e quem entra | Um reserva entra uma vez só. |

A **carga** é o número que a preparação física usa (por exemplo, PSE × minutos, a sessão-RPE). O sistema não calcula a carga: só guarda e soma.

Todas as tabelas têm `clube_id` e isolamento por clube.

## Minutos jogados

Os minutos são calculados a cada consulta (`Minutagem.calcular`) e nunca gravados. A conta usa:

- a escalação salva da partida (titulares e reservas);
- a duração da partida;
- as substituições;
- os vermelhos com minuto, que vêm da disciplina.

As regras:

1. O titular joga desde o minuto 0. O reserva joga a partir do minuto em que entra.
2. O atleta sai no minuto da substituição, no minuto do vermelho ou no fim da partida.
3. Vermelho sem minuto não encerra o tempo do atleta, porque não há como saber quando ele saiu. Lance o cartão com o minuto.
4. Quem sai precisa estar em campo naquele minuto, e o minuto não passa da duração. Há no máximo `gf.carga.maximo-de-substituicoes` trocas.
5. Se as substituições salvas ficarem inconsistentes (por exemplo, depois de mudar a escalação), a consulta usa só a escalação e devolve o motivo em `inconsistencia`. A tela mostra um aviso.

Só entram no painel as partidas **encerradas** do clube que têm escalação salva. Duração e substituições só podem ser registradas com a partida em andamento ou encerrada.

## Painel

Os períodos são de 7, 14 ou 28 dias. A API aceita até `gf.carga.periodo-maximo-dias` dias. Para cada atleta do elenco ativo, o painel mostra:

- sessões, minutos de treino e carga somada;
- jogos e minutos jogados;
- **jogos em sequência**: partidas seguidas do clube, dentro do período, em que o atleta jogou;
- último jogo e dias desde ele;
- **menor intervalo**: menor número de dias entre dois jogos do atleta no período.

## Permissões

| Ação | GESTOR | PREPARACAO_FISICA | COMISSAO_TECNICA | MEDICO e ANALISTA |
|---|---|---|---|---|
| Resumo do grupo (`GET /carga/resumo`) | sim | sim | sim | não |
| Detalhe do atleta, lançar, importar e apagar carga | sim | sim | não | não |
| Ver minutos da partida | sim | sim | sim | sim |
| Registrar duração e substituições | sim | sim | sim | não |

## Modelo de CSV

Na tela, o botão **Baixar modelo** gera este arquivo:

```csv
atleta;data;sessao;minutos;carga;pse
João Pedro;07/12/2026;1;75;450;6
Caio Lima;07/12/2026;1;60;300;
Caio Lima;07/12/2026;2;40;200;5
```

| Coluna | Obrigatória | Formato |
|---|---|---|
| `atleta` | sim | Nome do atleta como está no elenco ativo. Acento e maiúsculas não importam. Nome repetido no elenco é recusado: renomeie um dos dois. |
| `data` | sim | `dd/mm/aaaa` ou `aaaa-mm-dd`. Não pode ser no futuro. |
| `sessao` | não | 1 a 3. Em branco vale 1. |
| `minutos` | sim | Inteiro de 1 a 600. |
| `carga` | sim | Número de 0 a 999999,99. Aceita vírgula ou ponto decimal. |
| `pse` | não | Inteiro de 0 a 10. |

Mais detalhes:

- O separador pode ser `;` ou `,`, detectado pelo cabeçalho. Campos com o separador vão entre aspas.
- A ordem das colunas é livre. Colunas a mais são ignoradas.
- O arquivo pode ser UTF-8, com ou sem BOM. Se não for UTF-8 válido, é lido como Windows-1252, o padrão do Excel no Brasil.
- O limite é de 5.000 linhas e 2 MB.
- As linhas válidas são gravadas e as inválidas voltam numa lista de erros, com o número da linha. A primeira linha de dados é a 2.
- A mesma combinação de atleta, data e sessão repetida no arquivo é erro. Se ela já estiver no banco, a linha nova substitui a antiga, então importar de novo não duplica.

## Configuração (`gf.carga.*`)

| Propriedade | Padrão | Uso |
|---|---|---|
| `duracao-padrao-min` | 90 | Duração da partida sem duração registrada |
| `maximo-de-substituicoes` | 5 | Trocas aceitas por partida (regra atual da IFAB) |
| `periodo-maximo-dias` | 366 | Maior período consultável no painel |

Os padrões são suposições registradas na T016. Confira o regulamento de cada competição. Copa com prorrogação, por exemplo, permite uma troca a mais.
