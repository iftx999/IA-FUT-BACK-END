# IA de análise do adversário

Para cada jogo, a IA monta um relatório do adversário a partir dos fatos verificados. O pipeline calcula os números e o LLM só interpreta e redige.

## Entradas

- Fatos verificados: lesionados, suspensos, pendurados e provável escalação.
- Histórico recente e estatísticas por jogador.
- Padrão tático: formação, construção, pressão e bola parada.
- Seu elenco: status, cartões e fadiga (nunca dado clínico).

## Conteúdo do relatório

| Item | O que traz |
|---|---|
| Cartões amarelos | Pendurados e suspensos do adversário e do seu time, e quem corre risco no jogo |
| Lesões | Lesionados, em retorno e dúvidas do adversário, só com o que as fontes informam |
| Possíveis escalações | Titulares e reservas prováveis, com selo de confiança e a formação mais usada |
| Batedores de falta | Quem cobra faltas diretas e o histórico recente |
| Batedor de pênalti | Cobrador principal e alternativos, com histórico de conversão |
| Escanteios | Quem cobra, de qual lado, quem finaliza e como o adversário defende |
| Como joga | Padrão tático e onde é vulnerável |
| Cruzamento | Onde seus atletas têm vantagem ou desvantagem |

Bola parada depende de dados detalhados de cada lance, que costumam vir de provedores pagos. Quando a fonte não tiver o dado, o relatório escreve "sem dado".

## Relatório automático após cada jogo

1. O resultado final é confirmado pela fonte oficial e a partida é registrada como encerrada.
2. O seu time é atualizado: cartões, suspensões, minutos, carga e tabela.
3. O sistema identifica o próximo adversário e coleta nas fontes do catálogo.
4. A verificação cruzada transforma os dados em fatos ou rumores.
5. O relatório é gerado e validado.
6. A comissão técnica recebe a notificação com resumo e link.
7. Nas coletas seguintes (48 h, 24 h e 2 h antes) o relatório é revisado e a comissão é avisada do que mudou.

## Abordagem técnica

1. Os dados estruturados das fontes ficam no banco, com fonte e confiança.
2. Um pipeline determinístico calcula métricas e indicadores (dossiê do adversário, versionado).
3. O LLM redige o relatório sobre o dossiê (saída estruturada, validada com Pydantic) e cita a fonte de cada afirmação.
4. Uma validação automática confere números e citações contra o dossiê. Relatório que falha não é publicado.
5. Afirmação sem fato verificado não entra no texto.

## Dossiê do adversário (T024)

O dossiê é o conjunto de números que alimenta o relatório. É calculado por código, no módulo `adversario` do back-end (domínio puro `CalculoDoDossie`), a partir das partidas e dos fatos verificados do clube. O LLM recebe o dossiê pronto e não calcula nada.

**Como gerar e ler:** `POST /api/v1/partidas/{partidaId}/dossies` calcula com os dados de agora e grava como nova versão; `GET /api/v1/partidas/{partidaId}/dossies` lista as versões (da mais nova) e `GET /api/v1/dossies/{id}` devolve uma versão. Perfis: GESTOR, COMISSAO_TECNICA e ANALISTA. A tela fica em `/calendario/partidas/{id}/adversario`, pelo botão "Adversário" na partida do clube.

**Versionamento:** cada geração é uma linha nova em `dossie_adversario` (versão 1, 2, 3... por partida). Nada é alterado nem apagado. O campo `formato` é a versão da estrutura (hoje 1) e muda quando um campo mudar de sentido.

**Métrica:** todo número é uma métrica com três campos:

| Campo | Conteúdo |
|---|---|
| `valor` | O número ou a lista. Nulo quando não há dado. |
| `semDado` | Por que não há valor (ex.: "As fontes do clube não entregam os minutos dos jogadores do adversário"). Nulo quando há valor. |
| `origens` | Partidas (`PARTIDA`) e fatos verificados (`FATO`) usados no cálculo. Vazia quando não há dado. |

Dado ausente nunca é estimado: sai como "sem dado".

**Estrutura (formato 1):**

| Campo | O que traz | Origem |
|---|---|---|
| `partidaId`, `competicaoId`, `adversarioId`, `adversarioNome` | A partida de referência e o adversário | |
| `referenciaEm` | Data da partida: só entram jogos encerrados antes dela | |
| `forma` | Últimos jogos (padrão 5, `gf.adversario.jogos-na-forma`), do mais recente: mando, oponente (id e nome), placar e resultado | Partidas e fatos de resultado |
| `geral`, `comoMandante`, `comoVisitante` | Jogos, vitórias, empates, derrotas, gols pró e contra e médias por jogo (duas casas, arredondamento para cima no meio) | Partidas e fatos de resultado |
| `formacoes` | Formação mais citada pelas fontes (provável escalação e mudança tática) e as variações, com o número de citações. No empate, vale a citada por último | Fatos |
| `maisUtilizados` | Os 11 que mais foram titulares nos jogos da forma recente que têm escalação na fonte (T029). No empate, quem jogou por último | Partidas e fatos `ESCALACAO` |
| `jogadores[]` | Jogadores do adversário citados pelas fontes, em ordem alfabética: `status` (LESIONADO, SUSPENSO, DISPONIVEL ou INCERTO, com o selo da T023), `minutos`, `participacoesEmGol`, `cartoes` e `formaRecente` | Fatos |

**Regras do cálculo:**

- Só entram partidas ENCERRADAS, da mesma competição da partida de referência e anteriores a ela.
- A situação do jogador vem do fato mais recente sobre ele (data de publicação da matéria, ou do registro). Fato substituído, contestado ou de fonte desativada não conta. Se o mais recente está em conflito, a situação é INCERTO, com os dois lados nas origens.
- A formação é lida do texto do fato ("4-3-3", "4 - 2 - 3 - 1") e só vale se somar dez jogadores de linha. A formação usada em cada jogo da forma recente (fato `ESCALACAO`, T029) também conta como citação.
- Minutos, participações em gol, cartões e forma individual do adversário: "sem dado" até que uma fonte do clube entregue esses dados por jogador do adversário. Suspensos e pendurados por cartões não vêm do dossiê: vêm da conta da T029, que o relatório usa.

**Decisão em aberto:** quantos jogos formam a "forma recente" (padrão 5, configurável por `ADVERSARIO_JOGOS_NA_FORMA`), a confirmar com a comissão técnica.

## Relatório do adversário (T025)

O relatório é redigido pelo LLM sobre o dossiê e publicado só depois de validado. Decisões de selo e validação no ADR 0014.

**Como gerar e ler:** `POST /api/v1/partidas/{partidaId}/relatorios` gera um dossiê novo, pede o texto à IA, valida e grava como nova versão. Responde `502` ("Resposta da IA rejeitada") quando o texto não passa e, nesse caso, nada é gravado; `503` quando o serviço de IA está fora. `GET /api/v1/partidas/{partidaId}/relatorios` lista as versões e `GET /api/v1/relatorios/{id}` devolve uma. Geram: GESTOR, COMISSAO_TECNICA e ANALISTA. Leem: os três e os perfis que o gestor liberar (T028, abaixo).

**Fluxo:**

1. `MontagemDoRelatorio` (domínio puro) transforma o dossiê, os selos dos fatos e o status do próprio elenco em **itens**: frases curtas com os números já escritos ("Na competição: 37 jogos, 18 vitórias..."), cada uma com id (`C1`, `L1`, `E1`, `J1`, `X1`), selo e origens. O que falta vira frase de **sem dado**, escrita pelo sistema.
2. As seções com itens vão ao serviço de IA (`gerar-relatorio@v4`). Seção sem item não vai.
3. O serviço valida (seções pedidas, citações, números) e pede nova tentativa ao modelo quando falha.
4. O back-end valida de novo (`ValidacaoDoRelatorio`) e só então grava em `relatorio_adversario`, com os fatos citados em `fatos_citados`.

**Seções:**

| Código | Conteúdo | Itens |
|---|---|---|
| `CARTOES` | Pendurados e suspensos do adversário e do seu time | Fatos de suspensão; conta de cartões do adversário (T029), a mesma do campo, com os fatos de cartão como origem; status do elenco. Com cobertura parcial dos jogos dele, pendurados: sem dado |
| `LESOES` | Lesionados, retornos e dúvidas do adversário | Situação dos jogadores no dossiê. Fontes em conflito viram "dúvida" |
| `ESCALACAO` | Formação mais citada, variações e o que as fontes dizem da escalação | Formações e fatos de provável escalação. Mais escalados como titulares, quando a fonte trouxe as escalações usadas (T029); senão, sem dado |
| `COMO_JOGA` | Forma e desempenho geral, em casa e fora | Métricas do dossiê |
| `CRUZAMENTO` | Riscos, pontos de atenção e vantagens do seu time diante do adversário | Cálculo da T030 (abaixo) |

**Estrutura publicada (formato 1):** `secoes[]` com `codigo`, `titulo`, `afirmacoes[]` (`texto`, `selo`, `rotuloDoSelo`, `itens` citados) e `semDado[]`; `itens[]` com `id`, `secao`, `descricao`, `selo` e `origens` (partida, fato ou atleta do clube); `fatosCitados`; `modelo`, `versaoPrompt`, `tentativas` e `paragrafosRemovidos`. Também guarda o dossiê usado (`dossieId`, `dossieVersao`).

**Selos:** confirmado oficial, imprensa (confirmado por mais de uma fonte) e não confirmado. A afirmação vale pelo selo mais fraco entre os itens que cita (ADR 0014).

**Validação:** parágrafo sem citação é removido, e também a sugestão do cruzamento que não cita nenhum item do cruzamento. O relatório inteiro é recusado se citar item inexistente, escrever número que não está nos itens citados ("1,5" e "1.5" valem o mesmo), criar seção não pedida ou deixar sem texto uma seção que tinha dado.

**Dado clínico:** do próprio elenco só sai o status (`StatusDoAtletaServico`). O tipo da lesão nunca chega ao módulo nem ao prompt; o `RelatorioDoAdversarioIT` confere isso no pedido enviado.

**LLM simulado:** sem chave (docker-compose local e CI), o modelo simulado devolve um rascunho literal do dossiê, um parágrafo por item. Serve para testar o fluxo, não como texto final.

**Taxa de validação:** golden set do relatório com o LLM simulado, 11 de 11 casos (sugestões do cruzamento com e sem fundamento, completo, incompleto, fontes em conflito, dossiê vazio, bola parada com pênaltis, número corrigido na segunda tentativa, número inventado e seção inventada rejeitados). Com o modelo real, falta rodar (`IA_PROVEDOR=anthropic python -m ia_service.golden`) e registrar aqui; isso custa e depende da decisão da ADR 0013.

Exemplo de relatório gerado: `docs/exemplos/relatorio-do-adversario.md`.

## Relatório automático (T026)

Implementação do ciclo acima (`RelatorioAutomaticoServico`, módulo `adversario`). Cada passo é uma execução em `relatorio_automatico`: o relatório inicial de uma partida encerrada ou uma revisão antes do jogo. O agendador (`gf.adversario.automatico.agendador`, a cada 1 min) leva as execuções abertas adiante.

1. **Gatilho:** o `PartidaEncerrada` de uma partida que o time do clube jogou abre o relatório inicial na mesma transação do encerramento. Pode ser o encerramento lançado à mão ou o vindo da fonte. A chave única (clube, partida encerrada, marco) garante que o mesmo encerramento nunca abre dois relatórios.
2. **Seu time:** cartões, suspensões, minutos, carga e tabela já são calculados na consulta. A fadiga é reavaliada quando os minutos e a carga do jogo são lançados, e a cada hora (T017).
3. **Próximo jogo** (`ProximoConfronto`, puro): é o primeiro jogo agendado do clube depois da partida, em qualquer competição.
   - Se o clube já tem um jogo posterior encerrado, a execução é descartada. É o caso de uma importação de temporada, em que só a última partida encerrada segue.
   - Sem próximo jogo, a execução espera e avisa o analista uma vez. Segue sozinha quando o jogo for cadastrado ou importado.
   - Se outro encerramento já cobre o mesmo jogo, a execução é descartada.
4. **Coleta:** dispara uma coleta em cada fonte ativa (`ColetaServico.coletarAgora`). Espera todas terminarem e serem processadas pela importação e pelos textos, até `espera-da-coleta` (15 min). Fonte que falha fica de fora; a falha dela já vira alerta de coleta (T018).
5. **Verificação e relatório:** extrai os textos pendentes (até `lotes-de-extracao`) e gera o relatório (T025). O relatório e o aviso são gravados na mesma transação.
6. **Aviso:** "Relatório do adversário pronto" para a comissão técnica e o gestor, prioridade informativa. Leva o resumo ("12 afirmações em 4 seções (3 confirmadas oficialmente); 5 pontos sem dado.") e o link do relatório.
7. **Revisões:** uma por marco de `revisoes` (48 h, 24 h e 2 h antes), só os marcos que ainda vão chegar quando o inicial sai. A revisão roda `espera-da-revisao` (20 min) depois do marco, para a coleta agendada da fonte naquele horário ser extraída. Ela não dispara coleta própria.
   - Gera a versão seguinte e compara com a anterior (`MudancasNoRelatorio`). A comparação usa os itens e o "sem dado", nunca o texto do LLM: a mesma informação com outra redação não é mudança.
   - Com mudança, sai o aviso "Relatório do adversário atualizado" com a lista ("Possíveis escalações, agora: Formação mais citada pelas fontes: 4-4-2 (2 citações).").
   - Sem mudança, a versão fica no histórico sem aviso.
   - Revisão de jogo que já começou ou foi adiado é descartada.
8. **Falhas:** etapa que falha (IA fora do ar, texto recusado, erro inesperado) avisa o analista na primeira falha e tenta de novo a cada `espera-entre-tentativas` (10 min), até `tentativas` (3). Quando desiste, avisa de novo e pede para gerar pela tela. A falha de uma execução não segura as outras. O motivo do aviso é do sistema, nunca texto do LLM.

**Notificação com link:** a notificação ganhou `link`, um caminho do app. O sino e a lista abrem o link, e o e-mail o traz completo. O link do relatório abre a tela dele na versão do aviso.

Configuração em `gf.adversario.automatico.*`. Revisões, esperas e tentativas são premissas operacionais (decisões em aberto no README). Nos testes, o agendador fica desligado e o `RelatorioAutomaticoIT` chama `avancarDoClube`.

## Bola parada (T027, ADR 0015)

Sem provedor de eventos detalhados contratado (decisão em aberto na ADR 0015), a seção **Bola parada** do relatório (`BOLA_PARADA`, itens `B1`, `B2`...) traz:

| Item | Hoje | De onde vem |
|---|---|---|
| Batedor de pênalti | Total de cobranças e convertidas, cobrador principal e alternativos | Eventos de gol da API-Football (`Goal / Penalty` e `Goal / Missed Penalty`), sem a disputa por pênaltis |
| Batedores de falta | Sempre "sem dado" | Precisa de provedor de eventos detalhados |
| Escanteios | Sempre "sem dado" | Precisa de provedor de eventos detalhados |

- Cada cobrança importada vira um fato verificado `PENALTI` (cobrador, time, minuto, resultado), ligado à partida. Na verificação cruzada, o assunto é o lance (partida, time e minuto).
- O `CalculoDoDossie` conta só as cobranças das partidas que entraram no dossiê (encerradas antes do jogo, na competição). Fato substituído, contestado, em conflito ou de fonte desativada não conta. O mesmo lance em duas fontes conta uma vez.
- Principal é quem mais cobrou; no empate, quem cobrou por último. Cada cobrador aponta para os fatos dele, e o item do total aponta para as partidas e os fatos.
- Sem cobrança registrada, o item sai "sem dado", nunca "0 pênaltis": a fonte pode não ter coberto o jogo. Abaixo de `gf.adversario.minimo-de-penaltis` (padrão 1, em aberto), também sai "sem dado".
- O prompt (desde a v3) pede, na bola parada, só quem cobra e o histórico, sem recomendação de como defender (fora do escopo).
- O histórico cresce rodada a rodada: o conector traz os detalhes só da rodada do jogo do clube.
- Dossiê gravado antes da T027 lê a bola parada como "sem dado" ("gere uma nova versão").

## Tela do relatório (T028)

Em `/calendario/partidas/{id}/relatorio`. Cada afirmação leva o selo; clicar nele mostra as fontes (`GET /api/v1/relatorios/{id}/fontes`). "O que mudou" (`GET /api/v1/relatorios/{id}/mudancas`) compara os itens com a versão anterior ou com a escolhida. O PDF é a impressão do navegador, com os selos e as fontes numeradas no fim.

**Quem lê:** GESTOR, COMISSAO_TECNICA e ANALISTA sempre. O gestor libera PREPARACAO_FISICA e MEDICO na página do clube (`/api/v1/relatorios/acesso`). Por padrão, nenhum dos dois (premissa, em aberto).

## Escalação provável no campo (T029)

O campo tático alterna entre o seu time e o adversário. A escalação provável é calculada na consulta (`GET /api/v1/partidas/{partidaId}/escalacao-provavel`) pelo domínio puro `CalculoDaEscalacaoProvavel`, sem LLM. Lê quem lê o relatório.

**De onde saem os 11** (`base`), na ordem:

1. `JOGO`: a fonte já publicou a escalação deste jogo.
2. `FONTES`: uma fonte informou uma provável **completa** (11 nomes legíveis) depois do último jogo do adversário. A oficial vale mais; entre iguais, a mais recente. Contestada não conta.
3. `HISTORICO`: a última escalação na formação mais usada nas últimas `gf.adversario.escalacao-provavel.jogos-de-historico` (5) escalações.
4. Nada disso: "sem dado", com o motivo. O campo fica vazio.

**Baixas:** lesionado ou suspenso sai, e entra quem mais foi titular na mesma posição nesse histórico. Sem ninguém, a vaga fica "em aberto". Na base `FONTES`, só sai quem teve notícia depois da publicação. Notícia de lesão anterior a um jogo em que ele foi relacionado venceu; suspensão noticiada antes do último jogo vira "incerto".

**Selo de cada jogador:** o mais forte entre as fontes que o apontam para este jogo. Quem está ali só pelo histórico é "não confirmado": ter jogado a última partida não confirma a próxima.

**Cartões:** contados com a regra de suspensão da competição, só quando as fontes cobriram todos os jogos do adversário nela. Com cobertura parcial, "sem dado": um amarelo a menos mudaria quem está pendurado. A API-Football traz os detalhes da rodada do jogo do clube, então a cobertura completa depende de acompanhar a competição desde o início.

**Fadiga do adversário:** sempre "sem dado" (não há carga de treino dele).

**Nomes:** fontes escrevem diferente. Casam nomes iguais sem acento, ou com o primeiro nome abreviado e o resto igual ("J. Alonso" e "Junior Alonso"), se só um servir. Só o sobrenome ou o apelido não casa: "Pedro" não é "João Pedro". Cartão de um nome só parecido com o do jogador (mesmo sobrenome, por exemplo) deixa os cartões dele "sem dado", em vez de "nenhum amarelo". Baixa que não casa com ninguém aparece em "Fora do jogo", sem mexer no campo.

**Formação:** qualquer uma de dez jogadores de linha é desenhada. Se a fonte não publicou a formação ou a grade, os titulares ficam só na lista.

**Mudança:** o `MonitorDaEscalacaoProvavel` recalcula a do próximo jogo do clube a cada `gf.adversario.escalacao-provavel.monitor.intervalo` (5 min) e compara formação e titulares com a última vista (`escalacao_provavel_vista`). Mudou, avisa a comissão uma vez (`docs/05-notificacoes.md`). A primeira vista é só o ponto de partida, e perder o dado não é mudança.

## Limites

- O LLM não faz cálculo nem inventa informação ausente.
- Dado clínico não vai para o prompt: só o status do atleta.
- A saída é apoio à decisão da comissão técnica, não ordem.

## Serviço de IA (T021)

O serviço fica em `ia-service/` (Python, FastAPI) e o contrato em `docs/api/ia-service.openapi.json`. O back-end chama pela porta `ServicoDeIa` (módulo `ia`). Funcionamento:

- **Saída estruturada:** cada tarefa pede ao LLM um JSON no esquema de um modelo Pydantic. A validação é em duas camadas:
  1. O formato.
  2. As regras da tarefa:
     - Extração: o trecho que sustenta cada fato está no texto, copiado literalmente.
     - Relatório: todo parágrafo cita fatos do dossiê e todo número escrito aparece nos fatos citados.
- **Novas tentativas:** resposta que falha volta ao modelo com os motivos, no máximo `IA_NOVAS_TENTATIVAS` vezes. Esgotadas as tentativas, o serviço responde `502` e o back-end recebe `RespostaDaIaRejeitadaException`, sem dado nenhum.
- **Prompts:** ficam em `ia-service/prompts/<tarefa>/v<N>.md` e vale a maior versão. A versão vai na resposta e no log.
- **Golden set:** fica em `ia-service/golden/` e roda no CI com o LLM simulado. Localmente, com o modelo real, é usado para comparar modelos e prompts. Toda mudança de prompt ou de modelo roda o golden set.
- **Modelo:** trocar é configuração (`IA_MODELO`). A escolha está em aberto na ADR 0013.
- **Logs:** só metadados (requisição, tarefa, modelo, versão do prompt, tentativa, tempo e tokens), nunca o texto nem segredos.
- **Autenticação:** token de serviço (`IA_TOKEN_SERVICO`, 16 ou mais caracteres) em `Authorization: Bearer`. A correlação vai em `X-Correlation-Id`.

## Cruzamento com o seu elenco (T030)

A seção "Cruzamento com o seu time" sai do domínio puro `CalculoDoCruzamento`. Cada item tem tipo, selo e origens, e o LLM só sugere em cima deles. É apoio à decisão da comissão, não uma ordem.

| Tipo | Quando |
|---|---|
| `RISCO` | Atleta lesionado ou suspenso (com quantos outros há na posição); fadiga alta na data do jogo (um item com todos os atletas); titular escalado que não pode jogar; confronto direto de um atleta com fadiga alta; menos gente no meio-campo; números piores que os do adversário |
| `ATENCAO` | Atleta em retorno ou pendurado; fadiga média; confronto direto de quem está em retorno ou pendurado; titular do adversário pendurado ou em dúvida; histórico equilibrado contra a formação dele |
| `VANTAGEM` | Titular do último jogo do adversário fora; confronto direto com um substituto ou com a vaga em aberto; mais gente no meio-campo; números melhores que os do adversário; elenco sem baixas |

**Confronto direto:** precisa da escalação salva para o jogo no campo tático e da provável do adversário, as duas com formação. A defesa de um enfrenta o ataque do outro, e o meio enfrenta o meio. Cada jogador fica diante do mais próximo no campo, com o lado do adversário espelhado. Só vira item quando há um motivo calculado (fadiga, status ou substituição). Sem escalação salva, sai "sem dado": a do jogo anterior não é usada como palpite.

**Números:** gols marcados e sofridos por jogo dos dois times no mando do jogo; o adversário no mando diante da média geral dele; e o histórico do seu time contra a formação provável dele. "Estilo do adversário" hoje é a formação, o único padrão tático que as fontes trazem.

**Decisões em aberto** (confirmar com a comissão técnica), em `gf.adversario.cruzamento.*`: amostra mínima de 3 jogos (`ADVERSARIO_CRUZAMENTO_MINIMO_DE_JOGOS`) e diferença mínima de 0,25 gol por jogo (`ADVERSARIO_CRUZAMENTO_DIFERENCA_DE_GOLS`).

**Dado do elenco:** só nome, posição, status e nível de fadiga. Os motivos da fadiga e qualquer dado clínico ficam de fora do pedido ao LLM. Se as regras de fadiga em uso são as sugeridas, o item avisa que a preparação física ainda não revisou.

**Sugestão sem fundamento:** o serviço de IA recusa e pede de novo a sugestão que não cita um item do cruzamento. O back-end confere outra vez e a remove. Se não sobrar nenhuma, o relatório não é publicado. A validação confere citações e números; ela não garante que o sentido da frase bate com o item, por isso cada sugestão mostra de onde veio.

**Descarte:** gestor e comissão técnica descartam uma sugestão escolhendo um motivo de uma lista fechada (`PUT /api/v1/relatorios/{id}/descartes/{posicao}`) e podem desfazer (`DELETE`). Fica em `sugestao_descartada`, que nunca perde linha: desfazer só marca quando e por quem. O descarte se liga aos itens que sustentam a sugestão, não ao texto: vale nas outras versões do relatório da partida e deixa de valer se um dado mudar. Sugestão descartada não sai no PDF.

Exemplo: `docs/exemplos/relatorio-com-cruzamento.md`.
