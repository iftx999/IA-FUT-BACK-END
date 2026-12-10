# T014 · Fatos verificados e rastreabilidade

- **Fase:** 2
- **Depende de:** T013
- **Status:** em andamento (falta o CI verde; o dado real depende do provedor da T013)

## Contexto

Gate da fase 2: cada dado com fonte e nível de confiança. Esta tarefa cria o modelo de "fato" que a IA da fase 3 vai consumir. Nada aqui usa LLM.

## Objetivo

Todo dado externo que entra no sistema é um fato com origem, data e confiança, consultável.

## Escopo

- Entidade FatoVerificado: tipo (por exemplo, resultado, cartão, suspensão, lesão informada), valor estruturado, nível de confiança (OFICIAL, CONFIRMADO_POR_VARIAS, RUMOR), fontes, URL, data e hora da coleta.
- Regra inicial no domínio (ainda sem verificação cruzada): dado de fonte marcada como oficial entra como OFICIAL. Dado de qualquer outra fonte entra como RUMOR até a fase 3.
- Cada ColetaBruta liga-se aos fatos que dela saíram.
- Endpoint e tela do ANALISTA para consultar fatos por tipo, time, confiança e período, com link para a coleta original.
- Todo dado externo exibido nas telas existentes (resultados e cartões importados) mostra um selo de origem.

## Fora de escopo

- Extração a partir de texto, verificação cruzada, relatório.

## Critérios de aceite

- [x] Todo resultado ou cartão importado tem um FatoVerificado com fonte, URL, data e confiança.
- [x] Dado de fonte não oficial nunca aparece como oficial.
- [x] Dá para ir do fato à ColetaBruta que o originou.
- [x] Telas mostram o selo de origem sem expor URL interna sensível.

## Testes

- Unitários da regra de atribuição de confiança.
- Integração: criação de fatos a partir de uma coleta e consulta com filtros.

## Definição de pronto

Critérios marcados e `docs/03-coleta-e-verificacao.md` atualizado com o modelo real.

## Notas da implementação (2026-12-08)

- Módulo `verificacao`:
  - domínio puro: `AtribuicaoDeConfianca`, `UrlPublica`, `NovoFato`;
  - migração V18: `fato_verificado` e `fato_coleta`, com RLS;
  - `RegistroDeFatos`, chamado pelo `ImportadorDeColeta` na transação da coleta;
  - `ConsultaDeFatos` (ANALISTA e GESTOR) e `OrigensDosDados` (selo, todos os perfis).
- Front:
  - tela `/fatos` com filtros e o caminho até as coletas;
  - componente `app-selo-origem` no resultado da partida e nos cartões da partida.
- Testes:
  - unitários: `AtribuicaoDeConfiancaTest`, `UrlPublicaTest`, `NovoFatoTest`;
  - integração: `FatosVerificadosIT` (criação a partir de coleta, filtros, coleta de origem, oficial × rumor, reimportação sem duplicar, isolamento por clube, coleta inválida) e `MatrizDePerfisIT`;
  - front: `fatos.spec`, `rotulos.spec` e o selo em `cartoes-da-partida.spec`.
- Decisões assumidas (configuráveis ou fáceis de mudar; validar com o analista):
  - API esportiva entra como RUMOR, porque a regra da tarefa só reconhece fonte do tipo oficial. Se o clube quiser tratar a API contratada como oficial, basta cadastrá-la com tipo `OFICIAL`.
  - O período do filtro é pela data da coleta, não pela data da partida.
  - Partida que espera nome na revisão não gera fato. Cartão do elenco que espera nome gera, sem item ligado, e ganha o item quando o nome é resolvido.
