# T023 · Verificação cruzada e níveis de confiança

- **Fase:** 3
- **Depende de:** T014, T022
- **Status:** concluída

## Contexto

Este é o coração do sistema: só vira fato o que uma fonte oficial confirma ou o que duas ou mais fontes independentes sustentam. O restante fica como rumor. Esta lógica é **determinística, no backend**, e não depende de LLM.

## Objetivo

Promover, rebaixar e marcar conflito entre fatos conforme as fontes.

## Escopo

- Regra de promoção no domínio:
  - dado de fonte OFICIAL: confiança OFICIAL;
  - dado sustentado por duas ou mais fontes **independentes**: CONFIRMADO_POR_VARIAS;
  - qualquer outro: RUMOR.
- Definição de "fontes independentes": fontes diferentes que não sejam a mesma origem republicada. Critério inicial: domínios e fontes de catálogo distintos; ajustar com o ANALISTA. Documentar.
- Peso de confiança da fonte (T020) entra no cálculo e é registrado no fato.
- Conflito: duas fontes dizem coisas opostas sobre o mesmo fato. O fato fica marcado como EM_CONFLITO, com as fontes de cada lado, e gera alerta para o ANALISTA (T018).
- Fato muda com o tempo: um novo fato do mesmo tipo e atleta substitui o anterior, mantendo o histórico.
- Fonte desativada ou removida do catálogo não apaga fatos antigos, mas os marca para reavaliação.
- Selos usados no relatório: confirmado oficial, imprensa e não confirmado.

## Fora de escopo

- Geração de texto (T025), peso de confiança aprendido automaticamente.

## Critérios de aceite

- [x] Fato de fonte oficial é OFICIAL. Duas fontes independentes concordando geram CONFIRMADO_POR_VARIAS. Uma só fonte não oficial é RUMOR.
- [x] A mesma notícia republicada por dois sites não conta como duas fontes.
- [x] Informações opostas geram EM_CONFLITO e alerta ao ANALISTA.
- [x] O histórico de mudanças de um fato é consultável.
- [x] A regra é totalmente testada sem chamar nenhum LLM.

## Testes

- Unitários com tabela de casos: uma fonte, duas independentes, duas republicadas, oficial contra imprensa, conflito, mudança no tempo.
- Integração: do fato candidato ao fato promovido, com alerta de conflito.

## Definição de pronto

Critérios marcados e `docs/03-coleta-e-verificacao.md` com a regra de independência documentada.

## Notas de implementação

- Domínio puro em `verificacao/dominio` (`VerificacaoCruzada`, `AssuntoDoFato`, `Afirmacao`, `SeloDoRelatorio`); aplicação em `VerificacaoDeFatos`, chamada pelo `RegistroDeFatos` e pelo evento `FonteAlterada` do catálogo.
- V23: assunto, sentido, situação, peso da fonte, fontes independentes e `reavaliar` em `fato_verificado`; tabela `fato_historico` com RLS.
- Valores padrão em aberto: janela de substituição 7 dias e peso mínimo 0,80 (`docs/03-coleta-e-verificacao.md`).
- Tela de fatos: filtro por situação, selos de conflito e reavaliação, histórico e outras fontes do mesmo assunto no detalhe.
