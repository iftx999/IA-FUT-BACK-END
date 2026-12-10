# ADR 0012 · Quem pode adicionar fontes ao catálogo

- **Data:** 2026-12-09
- **Status:** proposta (o mecanismo está implementado; o padrão de cada clube é decisão dele)

## Contexto

A T020 deixa em aberto se qualquer usuário ou só o gestor pode adicionar fontes ao catálogo do clube. Fonte nova muda o que a IA lê e, depois de liberada, o que entra no relatório. Também faz o servidor buscar uma URL indicada pelo usuário. O responsável pelo produto ainda não decidiu, e clubes diferentes devem querer coisas diferentes.

## Opções consideradas

1. **Só o GESTOR.** É o mais seguro, mas trava o analista, que é quem conhece as fontes do adversário.
2. **Qualquer usuário.** Dá mais alcance, mas qualquer perfil (inclusive médico e comissão) mexeria no que a IA lê.
3. **Regra por clube**, com três valores: `SO_GESTOR`, `GESTOR_E_ANALISTA` e `TODOS`.

## Decisão

Opção 3, com o padrão `GESTOR_E_ANALISTA`, que é o pedido pela T020. A regra fica em `regra_catalogo_fontes` (uma linha por clube; sem linha vale o padrão). Só o GESTOR muda a regra (`PUT /fontes/catalogo/quem-adiciona`). O `@PreAuthorize` de adicionar consulta a regra pelo bean `permissaoDoCatalogo`.

Valem também estas salvaguardas:

- Adicionar exige confirmar que o clube tem direito de coletar da fonte. O sistema registra quem adicionou e quando (`adicionada_por`, `direito_confirmado_em`).
- Imprensa nasce "só alertar", e a fonte indicada pelo clube também, salvo pedido explícito. Ajustar peso e modo continua só com o GESTOR.
- O conector confere a URL antes de gravar. Só http e https são aceitos, sem usuário e senha na URL. Endereço interno é recusado, também depois de resolver o nome. O RSS precisa ser um feed de verdade e não segue redirecionamento.

## Consequências

- O clube que quiser outra regra muda na tela "Catálogo de fontes", sem código.
- Com `TODOS`, qualquer perfil lista e adiciona fontes, mas não edita nem pausa.
- O peso padrão por tipo (`gf.fontes.peso-padrao`: 0,95; 0,90; 0,60; 0,40; 0,50) é premissa em aberto, a validar com o analista.
- Entre a checagem do endereço e a requisição, o DNS pode mudar (rebinding). O risco é aceito porque a checagem se repete a cada coleta e só feeds XML são lidos.
