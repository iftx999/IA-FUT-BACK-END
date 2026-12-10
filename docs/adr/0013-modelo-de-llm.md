# ADR 0013 · Modelo de LLM do serviço de IA

- **Data:** 2026-12-09
- **Status:** proposta (falta rodar o golden set com os modelos reais e o responsável decidir)

## Contexto

A T021 cria o serviço de IA e deixa em aberto o modelo, pesando custo e qualidade em português. O serviço faz duas coisas:

- Extrai fatos de textos de imprensa e de notas oficiais. É muito volume e cada pedido é curto.
- Redige o relatório do adversário. Há poucos relatórios por rodada, cada um com um dossiê maior e mais exigente: cada parágrafo cita fatos e não pode inventar número.

O serviço já valida toda resposta (formato e regras) e repete quando ela falha, então um modelo mais fraco custa em novas tentativas e em respostas rejeitadas.

## Opções consideradas

Preços da Anthropic por milhão de tokens (entrada / saída), da tabela de 03/11/2026:

| Modelo | Preço | Para quê |
|---|---|---|
| Claude Opus 5.5 (`claude-opus-5-5`) | US$ 4 / US$ 20 | Padrão atual da Anthropic; melhor fidelidade a regras e citações |
| Claude Sonnet 5.5 (`claude-sonnet-5-5`) | US$ 2 / US$ 10 | Metade do custo; candidato para o relatório |
| Claude Haiku 5.5 (`claude-haiku-5-5`) | US$ 0,10 / US$ 0,50 (até 100 mil tokens de entrada) | Candidato para a extração em volume |

Estimativa por clube e por rodada, a conferir com dados reais:
- 100 textos de cerca de 2 mil tokens de entrada e 500 de saída.
- 4 versões do relatório de cerca de 10 mil tokens de entrada e 3 mil de saída.

| Modelo | Custo por rodada | Custo na temporada (38 rodadas) |
|---|---|---|
| Opus 5.5 | ~US$ 2,20 | ~US$ 85 |
| Sonnet 5.5 | ~US$ 1,10 | ~US$ 42 |
| Haiku 5.5 na extração e Opus 5.5 no relatório | ~US$ 0,45 | ~US$ 17 |

Outros provedores ficam possíveis pela interface `ClienteLLM`, mas exigem um novo adaptador.

## Decisão (proposta)

1. Provedor Anthropic, com o modelo **trocável por configuração** (`IA_MODELO`, `IA_ESFORCO`). Padrão inicial: `claude-opus-5-5` com esforço `high`, até haver a comparação.
2. Saída estruturada pelo esquema JSON do modelo Pydantic. A validação é sempre nossa, em duas camadas: formato e regras da tarefa. As novas tentativas são configuráveis (`IA_NOVAS_TENTATIVAS`, padrão 1).
3. Se o modelo recusar, a API tenta o modelo de reserva (`fallbacks: "default"`), configurável por `IA_RESERVA_EM_RECUSA`.
4. Antes de fixar, rodar o golden set com Opus 5.5, Sonnet 5.5 e Haiku 5.5 e comparar acerto, tentativas e custo. Se o Haiku acertar a extração, separar o modelo por tarefa (mudança pequena: uma configuração por tarefa).

## Consequências

- O CI usa o LLM simulado e não gasta nada. A rodada com o modelo real é local e manual, porque custa e precisa da credencial do clube ou da empresa.
- Os textos de imprensa e os dossiês saem para a API da Anthropic. Dado clínico não sai, por regra do back-end (ADR 0006). Antes de produção, confirmar a retenção de dados e o contrato com o provedor (LGPD).
- O custo acima é estimativa e precisa ser medido com os tokens reais, que o serviço registra por chamada.
