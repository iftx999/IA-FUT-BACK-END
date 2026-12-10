# Modelo de tarefa

Todo arquivo em `tasks/` segue este formato. Copie e preencha para criar tarefas novas.

```markdown
# T000 · Título curto

- **Fase:** 1
- **Depende de:** T000 (ou "nenhuma")
- **Status:** pendente | em andamento | concluída

## Contexto

Por que a tarefa existe e onde se encaixa. Link para o documento de referência.

## Objetivo

Uma frase com o resultado esperado.

## Escopo

O que será feito, em itens verificáveis.

## Fora de escopo

O que NÃO será feito nesta tarefa, para evitar que a tarefa cresça.

## Critérios de aceite

- [ ] Comportamento observável 1
- [ ] Comportamento observável 2

## Testes

Que testes devem existir (unitários, integração, ponta a ponta).

## Definição de pronto

Critérios marcados, testes passando no CI, OpenAPI atualizado quando houver API, documentação ajustada.
```

## Regras para escrever boas tarefas

- Cabe em um a dois dias de trabalho. Se for maior, divida.
- Critérios de aceite descrevem comportamento que dá para conferir, não intenções.
- "Fora de escopo" é obrigatório. É a parte que mais evita retrabalho.
- Regra de negócio vira teste de domínio. Se não há teste, a regra não está pronta.
- Não invente valor de regra (limites, prazos, critérios). Se o valor não foi definido, a tarefa pede configuração e marca a decisão como em aberto.
- Cada fase só começa depois do gate da fase anterior.

## Ciclo de vida

1. A tarefa nasce `pendente`.
2. Ao começar, muda para `em andamento`.
3. Ao concluir, marque os critérios, mude para `concluída` e registre decisões relevantes em `docs/adr/`.
