# T028 · Tela do relatório e envio à comissão técnica

- **Fase:** 3
- **Depende de:** T025, T026
- **Status:** concluída (falta o CI verde)

## Contexto

O relatório precisa ser fácil de ler no celular e no computador, com a origem de cada afirmação visível.

## Objetivo

Tela do relatório do adversário, histórico de versões e exportação.

## Escopo

- Tela do relatório do próximo confronto: seções de cartões, lesões, possíveis escalações, como o adversário joga, bola parada e cruzamento com o seu time.
- Selo de confiança em cada afirmação (confirmado oficial, imprensa, não confirmado) e link para a fonte. Clicar no selo mostra de onde veio.
- "Sem dado" claramente indicado.
- Histórico de versões e a visão "o que mudou" entre duas versões.
- Acesso a partir do calendário e da tabela do campeonato (clicar no adversário).
- Exportar o relatório em PDF para compartilhar com a comissão.
- Resumo na notificação (T026) leva ao relatório completo.
- Tema do clube aplicado, cores de status fixas. Layout responsivo e usável no celular.
- Perfis: COMISSAO_TECNICA e GESTOR veem tudo. Os demais veem o que a configuração do clube permitir.

## Fora de escopo

- Escalação provável no campo tático (T029), cruzamento avançado (T030).

## Critérios de aceite

- [x] O relatório abre a partir do calendário e da notificação.
- [x] Cada afirmação mostra selo e permite chegar à fonte.
- [x] A comparação entre versões destaca o que mudou.
- [x] O PDF gerado mantém selos e fontes.
- [x] Usável em largura de celular.

## Testes

- Front: componentes de selo e de comparação de versões.
- Ponta a ponta (Playwright): abrir a notificação, ver o relatório e exportar.

## Definição de pronto

Critérios marcados e gate da fase 3 verificado: cada afirmação cita a fonte no relatório.

## Notas da implementação

- Tela em `/calendario/partidas/:id/relatorio` (`?versao=` abre uma versão), aberta pelo detalhe da partida, pelo dossiê, pela classificação (clicar no adversário) e pelo link da notificação. O link antigo do dossiê (`?relatorio=`) segue para ela.
- Cada afirmação tem selo. Clicar mostra de onde veio (`GET /relatorios/{id}/fontes`): fatos com fonte, data, selo de hoje e URL pública; partidas; atletas do próprio clube. "Sem dado" fica num bloco próprio por seção.
- "O que mudou" (`GET /relatorios/{id}/mudancas?com=`) compara os itens de duas versões (`MudancasNoRelatorio`), nunca o texto do LLM, e destaca as afirmações novas e alteradas.
- PDF: impressão do navegador ("Salvar como PDF") com folha de estilo própria, que mantém os selos e numera as fontes no fim. Sem biblioteca de PDF no servidor.
- Perfis: GESTOR, COMISSAO_TECNICA e ANALISTA sempre leem. O gestor libera PREPARACAO_FISICA e MEDICO em Clube (`regra_relatorio_adversario`, V28, `/relatorios/acesso`), checado pelo bean `permissaoDoRelatorio`. **Premissa:** por padrão, ninguém além dos três.
- Um 403 desta tela agora é explicado nela (`telaExplicaO403`): o interceptor mandava para "acesso negado" antes de a mensagem aparecer. Corrigido junto com a T029.
- Testes: `relatorio-modelo.spec`, `selo-da-afirmacao.spec`, `relatorio.spec`, `acesso-ao-relatorio.spec`, `RelatorioDoAdversarioIT` e o ponta a ponta `e2e/relatorio.spec.ts` (encerra o jogo, espera o relatório automático, abre pela notificação, confere selos e gera o PDF), no desktop e no celular.
- **Gate da fase 3** ("cada afirmação cita a fonte no relatório"): garantido pela `ValidacaoDoRelatorio` (parágrafo sem citação não é publicado) e conferido na tela (um selo com fontes por afirmação). Com o LLM simulado; a rodada com o modelo real segue em aberto (ADR 0013).
- O PDF saía com a barra do celular e o painel de fontes aberto por cima do texto. Corrigido na folha de impressão; o ponta a ponta confere que a barra não aparece.
