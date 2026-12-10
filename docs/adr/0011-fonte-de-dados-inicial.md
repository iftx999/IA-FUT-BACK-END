# ADR 0011 · Fonte de dados inicial (cobertura, custo, licença)

- **Data:** 2026-12-08
- **Status:** aceita para desenvolvimento (API-Football, conta gratuita; falta o plano pago para a temporada atual)

## Contexto

A T013 pede uma fonte confiável de times, partidas, placares e cartões da Série A e B, com licença que permita uso comercial. A decisão envolve contrato e custo mensal, então não cabe ao desenvolvimento tomá-la sozinho. Enquanto isso, a parte que não depende do provedor foi implementada: formato padrão, importação idempotente, reconciliação de nomes e fila de revisão do analista (veja `docs/03-coleta-e-verificacao.md`).

## Opções consideradas

1. **API-Football (api-sports.io).** Cobre o Brasileirão A e B com partidas, eventos (cartões) e escalações. Planos com limite diário de requisições e plano gratuito para testes. Agregadores de terceiros informam que o uso comercial em aplicação própria é permitido e que a redistribuição dos dados brutos e o white-label não são. Os preços por faixa não foram confirmados direto no site do provedor. Fontes: [apisports.net](https://www.apisports.net/providers/apifootball), [aicup.tools](https://aicup.tools/en/tools/api-football).
2. **Sportmonks.** Página dedicada ao Brasileirão, teste gratuito de 14 dias e planos por pacote de ligas na página de preços. Contrato e termos mais formais, preço tende a ser maior. Fontes: [Brasileirão API](https://www.sportmonks.com/football-api/brasileirao-api/), [planos](https://www.sportmonks.com/football-api/plans-pricing).
3. **Site da CBF.** É a fonte oficial, mas não há API aberta nem licença comercial publicada. Os termos de uso restringem a reprodução do conteúdo, e os direitos de dados para apostas pertencem com exclusividade à Stats Perform. Usar só com autorização por escrito, nunca por scraping. Fonte: [termos de uso da CBF](https://www.cbf.com.br/termos-de-uso).

## Teste com a conta gratuita (2026-12-08)

- **Conta:** plano Free da API-Football, chave em `API_FOOTBALL_CHAVE` no `.env`.
- **Cobertura:** as Séries A (liga 71) e B (liga 72) aparecem com eventos, escalações e estatísticas nas temporadas 2024 a 2026.
- **Limite do plano grátis:** para 2026, a API responde "Free plans do not have access to this season, try from 2022 to 2024". Com 2024 ela funciona.
- **Uso possível do grátis:** desenvolver e testar o conector com respostas reais gravadas. Dados da temporada em curso exigem plano pago.

## Decisão

**Proposta:** começar pela API-Football num plano pago de entrada, depois de confirmar por escrito com o provedor:

- os termos para uso comercial interno, num SaaS que mostra os dados só aos usuários do clube;
- a cobertura de cartões da Série B.

A Sportmonks fica como alternativa se os termos ou a cobertura não servirem. A CBF entra só com autorização formal, como fonte oficial para conferência (T015).

O conector do provedor escolhido traduz a resposta para o formato padrão e grava a resposta original na `ColetaBruta`. A chave de API fica em variável de ambiente, fora do repositório.

## Consequências

- Até a decisão, nenhuma rodada real é importada. O caminho completo foi provado com respostas gravadas no formato padrão (`ImportacaoIT`).
- O primeiro conector real só precisa de um `ConectorDeFonte` (busca) e de um `LeitorDeDados` (tradução). Reconciliação, idempotência e fila de revisão não mudam.
- Custos e limites de requisição do plano escolhido precisam caber nas janelas de coleta configuradas (`antecedencias_min` das fontes).

## Implementação (2026-12-08)

O conector (`api-football`) e o leitor estão prontos e testados com respostas reais da Série A 2024. Detalhes na T013. Para passar à temporada em curso:

1. Assine um plano pago.
2. Deixe `API_FOOTBALL_DETALHES_EM_LOTE=true` (o padrão).
3. Cadastre a fonte com `https://v3.football.api-sports.io/fixtures?league=71&season=2026`; a Série B é `league=72`.
4. Ajuste `gf.ingestao.limites.api-football` ao limite do plano. Cada coleta faz três ou mais requisições.
