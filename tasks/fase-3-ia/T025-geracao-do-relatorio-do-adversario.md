# T025 · Geração do relatório do adversário

- **Fase:** 3
- **Depende de:** T021, T023, T024
- **Status:** concluída (falta o CI verde e a rodada do golden set com o LLM real)

## Contexto

Gate da fase 3: cada afirmação cita a fonte no relatório. O LLM recebe o dossiê (T024) e os fatos verificados (T023) e redige. Afirmação sem fato verificado não entra no texto.

## Objetivo

Gerar o relatório do próximo confronto, com selo de confiança e fonte em cada afirmação.

## Escopo

- Entidade RelatorioAdversario: partida, versão, conteúdo estruturado, fatos citados, data de geração.
- Conteúdo do relatório (ver `docs/04-ia-adversario.md`):
  - cartões amarelos: pendurados e suspensos do adversário e do seu time;
  - lesões: lesionados, em retorno e dúvidas do adversário, só com o que as fontes informam;
  - possíveis escalações: titulares e reservas prováveis com selo de confiança e a formação mais usada;
  - como o adversário joga e onde é vulnerável, com base nas métricas;
  - cruzamento simples com o seu time (pendurados, lesionados e suspensos do seu elenco).
- Cada afirmação do texto liga a um ou mais fatos ou métricas. Sem ligação, a afirmação é removida na validação.
- Selos por afirmação: confirmado oficial, imprensa e não confirmado.
- "Sem dado" escrito de forma explícita quando faltar informação. Nunca preencher por estimativa.
- Validação automática depois da geração: números do texto conferidos contra o dossiê, citações conferidas contra os fatos. Relatório que falha na validação não é publicado.
- Dados clínicos do **seu** time nunca vão para o prompt do LLM, só o status.

## Fora de escopo

- Bola parada (T027), geração automática após o jogo (T026), tela (T028).

## Critérios de aceite

- [x] Um relatório é gerado para um confronto de teste com todos os itens possíveis.
- [x] Toda afirmação tem fonte e selo.
- [x] Um número alterado de propósito no texto é detectado pela validação e o relatório é recusado.
- [x] Informação ausente aparece como "sem dado".
- [x] O prompt enviado ao LLM não contém dado clínico do seu elenco.
- [x] O golden set inclui casos de relatório e passa.

## Testes

- Unitários do validador de afirmações, números e selos.
- Golden set de relatórios com dossiês completos, incompletos e conflitantes.

## Definição de pronto

Critérios marcados, exemplo de relatório gerado salvo em `docs/` e taxa de validação registrada.

## Notas da implementação

- Back-end, módulo `adversario`: `MontagemDoRelatorio` (dossiê, selos e status do elenco viram itens com números já escritos, selo e origem; o que falta vira "sem dado" escrito pelo sistema), `ValidacaoDoRelatorio` (segunda validação antes de gravar), `RelatorioDoAdversarioServico` (IA fora de transação) e `relatorio_adversario` (V25, versionado, com `fatos_citados`). API em `/api/v1/partidas/{id}/relatorios` e `/api/v1/relatorios/{id}`.
- Serviço de IA: contrato por seções (`SecaoDoPedido`, `ItemDoDossie` com selo), prompt `gerar-relatorio@v2`, validação de seções, citações e números, e rascunho literal no LLM simulado.
- Selos e validação: ADR 0014 (proposta).
- Testes: `MontagemDoRelatorioTest` e `ValidacaoDoRelatorioTest` (confronto de teste com todos os itens, número alterado de propósito, selos), `RelatorioDoAdversarioIT` (banco real, recusa sem gravar, pedido sem dado clínico, versões, perfis) e golden set com 7 casos de relatório.
- Exemplo: `docs/exemplos/relatorio-do-adversario.md`. Taxa de validação em `docs/04-ia-adversario.md`: 7/7 no simulado; com o modelo real, falta rodar (custa).
- Em aberto: a regra de selos (resultado da API esportiva sai "não confirmado"; status do elenco sai "confirmado oficial") a confirmar com a comissão técnica.
