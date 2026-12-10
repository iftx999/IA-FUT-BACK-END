# T013 · Primeiro conector oficial ou API e reconciliação de nomes

- **Fase:** 2
- **Depende de:** T012
- **Status:** em andamento (falta o CI verde e o plano pago da API-Football para a temporada atual)

## Contexto

O maior risco do projeto é a qualidade, a cobertura e a licença dos dados externos. Esta tarefa começa por **uma** fonte confiável e prova o caminho completo.

## Objetivo

Importar dados reais de uma fonte oficial ou API esportiva e ligá-los corretamente a times e atletas do sistema.

## Escopo

- **Antes de codar:** avaliar as opções de fonte (site da CBF, API-Football, Sportmonks, outras) quanto a cobertura da Série A e B, custo, limites e **termos de uso e licença comercial**. Registrar a decisão em ADR. Se a licença não permitir uso comercial, parar e levantar com o responsável.
- Implementar um conector da fonte escolhida, na porta `ConectorDeFonte`. Preferir API e RSS a scraping.
- Dados da fonte nesta tarefa: times, partidas, resultados e cartões.
- Reconciliação de identidades: ligar o nome do time e do atleta na fonte ao Time e ao Atleta do sistema, com tabela de equivalências (nome na fonte, id externo, entidade interna). Casos ambíguos vão para uma fila de revisão manual do ANALISTA, nunca ligados por palpite.
- Segredos (chaves de API) fora do repositório.

## Fora de escopo

- Segunda fonte, imprensa, qualquer extração com LLM, verificação cruzada (fase 3).

## Critérios de aceite

- [x] Uma rodada real é importada com times, partidas e placares corretos. (Provado com respostas reais gravadas da API-Football, Série A 2024; a temporada atual depende do plano pago.)
- [x] Nomes ambíguos aparecem na fila de revisão e não são ligados automaticamente.
- [x] Reimportar a mesma rodada não duplica partidas nem cartões.
- [x] A ColetaBruta guarda a resposta original da fonte.
- [x] Falha ou limite da API gera falha de coleta registrada, sem dado parcial gravado como completo. (Falha: T012/T018. Conteúdo fora do formato: importação `INVALIDA` sem gravar nada.)

## Testes

- Unitários do mapeamento e da reconciliação com nomes parecidos (acentos, abreviações, homônimos).
- Integração com a fonte simulada (respostas gravadas), sem chamar a API real no CI.

## Definição de pronto

ADR da fonte (cobertura, custo, licença) registrado e critérios marcados.

## Notas da implementação (2026-12-08)

- Feito sem depender do provedor:
  - formato padrão (`DadosImportados`);
  - `ImportadorDeColeta` (processador de `coleta.concluida`);
  - reconciliação (`Reconciliador`, `equivalencia_externa`);
  - fila de revisão (`/api/v1/importacao/*`, tela `/importacao`);
  - resultado por coleta (`importacao_coleta`).
- Testes: `ReconciliadorTest`, `DadosImportadosTest` e `ImportacaoIT`, com rodada gravada, sem API real. O `ImportacaoIT` cobre:
  - fila de nomes ambíguos;
  - reimportação sem duplicar;
  - conteúdo inválido;
  - reaproveitar partida lançada à mão;
  - isolamento por clube.
- Configurável:
  - `gf.importacao.similaridade-minima` (0,6);
  - `gf.importacao.conectores-formato-padrao` (vazio em produção);
  - `gf.importacao.reimportar-ate` (20).
- Pendente: plano pago da API-Football para a temporada em curso. O plano gratuito só libera 2022 a 2024 e não aceita detalhes em lote.

## Conector da API-Football (2026-12-08)

- **Escolha do provedor.** O responsável escolheu a API-Football (ADR 0011) e criou a conta gratuita. A chave fica em `API_FOOTBALL_CHAVE`, no `.env`.
- **`ConectorApiFootball`** (`ingestao/adaptadores/apifootball`, código `api-football`).
  - A URL da fonte diz a liga e a temporada (`.../fixtures?league=71&season=2026`).
  - Cada coleta faz três buscas: os jogos da temporada inteira; os detalhes (cartões) dos jogos já iniciados da rodada do jogo do clube, em lotes de 20; e a classificação. As três respostas originais vão juntas num pacote (`api-football/v3`), gravado na coleta.
  - Com `API_FOOTBALL_DETALHES_EM_LOTE=false` (plano gratuito), busca os detalhes só do jogo do clube, reconhecido pelo nome do adversário. Buscar os 10 jogos da rodada estourou o limite por minuto (HTTP 429) no teste real.
  - Erros de credencial, de plano ou de parâmetro recusam a coleta. Limite de requisições e falha do servidor deixam a ingestão tentar de novo. A chave nunca vai para log nem para mensagem de erro.
- **`LeitorApiFootball`** (`importacao/adaptadores`).
  - Lê a situação pelo código curto da API. Código desconhecido recusa a coleta.
  - Calcula o minuto como tempo + acréscimo. Minuto negativo (cartão no banco antes do jogo) fica sem minuto.
  - Gera um id estável para cada cartão.
  - **Dois amarelos:** a API manda amarelo + vermelho no mesmo minuto, e o vermelho é descartado. Sem isso, a disciplina puniria duas vezes; os dados reais da rodada 38 trazem dois casos.
- **Testes** com respostas reais gravadas da Série A 2024 (`src/test/resources/api-football`: temporada, classificação e os 10 jogos da rodada 38, sem as estatísticas por atleta):
  - `ConectorApiFootballTest`, contra um servidor HTTP local;
  - `LeitorApiFootballTest`;
  - `ImportacaoApiFootballIT`, de ponta a ponta: nomes idênticos ligam sozinhos e "Atletico Goianiense", "RB Bragantino" e "Atletico Paranaense" vão para a revisão.
- **Limites conhecidos:**
  - cartões só da rodada coletada;
  - cada clube coleta a mesma competição separadamente (sem cache entre clubes);
  - o limite diário do provedor não é controlado (só o por minuto, `gf.ingestao.limites.api-football`);
  - o primeiro jogo do clube precisa existir no calendário para disparar a primeira coleta, que depois traz a temporada inteira.
