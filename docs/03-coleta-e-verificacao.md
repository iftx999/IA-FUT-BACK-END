# Coleta e verificação de informações

A IA busca informações em fontes externas de confiança, que o clube pode configurar, e só trata um dado como fato quando uma fonte o confirma. O que não for confirmado fica marcado como rumor.

## Catálogo de fontes

| Tipo | Exemplos | Confiança padrão |
|---|---|---|
| Oficial | CBF (súmulas, boletins, tabela, suspensões), site do clube adversário | Alta |
| API esportiva | API-Football, Sportmonks; Wyscout e InStat (pagas, mais completas) | Alta |
| Estatística aberta | FBref, Transfermarkt, SofaScore | Média |
| Imprensa | ge.globo, UOL, Lance e sites regionais, via RSS | Média a baixa |
| Definida pelo clube | URL, RSS ou perfil oficial indicado pelo usuário | Peso definido pelo clube |

Os exemplos precisam de validação antes da integração: termos de uso, licença comercial e cobertura da Série B. Prefira API e RSS a scraping.

## Como a coleta funciona

1. O agendador dispara coletas em horários fixos antes do jogo (48 h, 24 h e 2 h).
2. Conectores trazem o dado bruto por API, RSS ou página autorizada. O dado bruto é sempre guardado.
3. A IA extrai dados estruturados do texto: lesionados, suspensos, provável escalação.
4. Verificação cruzada, feita por código no backend: oficial vira OFICIAL; duas ou mais fontes independentes concordando viram CONFIRMADO_POR_VARIAS; o resto é RUMOR. Fontes que se contradizem geram EM_CONFLITO.
5. Cada dado guarda fonte, URL, data e hora da coleta e nível de confiança.
6. O relatório cita a origem de cada afirmação com um selo: confirmado oficial, imprensa ou não confirmado.

## Fontes independentes

Duas notícias que republicam a mesma origem contam como uma só fonte. Duas afirmações são da **mesma origem** quando têm qualquer um destes em comum (T023, `Afirmacao.mesmaOrigemQue`):

- a mesma fonte do catálogo;
- o mesmo domínio da URL (sem `www.`);
- o mesmo trecho citado (comparado sem acento, caixa nem espaços extras);
- o mesmo título de matéria.

A relação é transitiva: A republica B e B republica C são uma origem só. Ajustar com o ANALISTA e registrar aqui as exceções.

## Controle do usuário

- Ativar, desativar ou adicionar fontes ao catálogo do clube.
- Definir o peso de confiança de cada fonte.
- Marcar cada fonte como "só alertar" ou "pode alimentar o relatório". Imprensa nasce como "só alertar".
- Quem pode adicionar fontes novas é regra de cada clube (ADR 0012): só o gestor, gestor e analista (padrão) ou todos os perfis.

## Reconciliação de identidades

O nome de times e atletas muda de fonte para fonte. Mantém-se uma tabela de equivalências (nome na fonte, id externo, entidade interna). Casos ambíguos vão para revisão manual do ANALISTA, nunca são ligados por palpite.

Como funciona (T013, tabela `equivalencia_externa`):

- **Chave.** Fonte, tipo (competição, time, atleta, partida, cartão) e id externo. Quando a fonte não dá id ao atleta, a chave é `nome:<nome normalizado>`.
- **Normalização.** O nome é normalizado: sem acento, sem pontuação e sem caixa. Nos times, também saem termos como "EC", "FC", "Futebol Clube" e "de". Assim, "Grêmio FBPA" vira "gremio".
- **Ligação automática.** Só acontece quando exatamente um candidato tem o nome normalizado idêntico.
- **Revisão.** Abreviação ("Atlético-MG"), nome parecido e homônimo vão para a fila. Cada item leva até 5 sugestões, com semelhança mínima de `gf.importacao.similaridade-minima` (padrão 0,6).
- **Decisão gravada.** O que o analista ligou ou ignorou vale nas próximas importações. Um pendente é tentado de novo a cada importação, porque o atleta pode ter sido cadastrado depois.
- **Reimportação.** Ligar ou ignorar reimporta as coletas da fonte que ficaram com pendência, até `gf.importacao.reimportar-ate` (padrão 20).
- **Candidatos.** Times são globais. Atletas são só os ativos do clube. Competições são as do clube na mesma temporada.

Tela: **Revisão de nomes** (`/importacao`), para ANALISTA e GESTOR.

## Formato padrão e importação

Cada conector entrega a resposta original da fonte, que fica na `ColetaBruta`. Um `LeitorDeDados` traduz essa resposta para o formato padrão: `DadosImportados`, em JSON no caso de fontes que já falam esse formato (conectores listados em `gf.importacao.conectores-formato-padrao`).

```json
{
  "competicao": { "id": "71", "nome": "Brasileirão Série A", "temporada": 2026 },
  "partidas": [
    {
      "id": "1001", "rodada": 12, "dataHora": "2026-07-12T21:30:00Z", "situacao": "ENCERRADA",
      "mandante": { "id": "t-10", "nome": "Grêmio" },
      "visitante": { "id": "t-20", "nome": "São Paulo" },
      "placar": { "mandante": 2, "visitante": 1 },
      "cartoes": [
        { "id": "c-1", "atleta": { "id": "p-1", "nome": "João Pedro" }, "time": "t-10", "tipo": "AMARELO", "minuto": 33 }
      ]
    }
  ]
}
```

Regras da importação (`ImportadorDeColeta`, um processador de `coleta.concluida`, na transação da coleta):

- **Tudo ou nada.** Conteúdo fora do formato não grava nada. A importação fica `INVALIDA`, com o campo que falhou (ex.: "campo ausente ou inválido: partidas[0].rodada"). Exemplos de conteúdo fora do formato: placar em partida que não começou, partida encerrada sem placar, cartão de time que não joga a partida.
- **Partida com nome pendente.** Se a competição ou um dos times não está ligado, a partida não entra e conta como pendente.
- **Sem duplicar.** A partida importada fica ligada ao id da fonte. Se o clube já lançou o mesmo confronto à mão (mesma competição, mandante e visitante), a importação reaproveita essa partida. O placar e a situação só são regravados quando mudam.
- **Cartões.** Só os do elenco do clube entram na disciplina. Os do adversário ficam só como fatos verificados (T014). Cada cartão fica ligado ao id da fonte. Cartão que a disciplina recusaria (partida não iniciada, segundo vermelho) conta como recusado, sem derrubar a importação.
- **Resultado por coleta.** Fica em `importacao_coleta`, com situação `COMPLETA`, `COM_PENDENCIAS` ou `INVALIDA` e as contagens, e aparece em "Importações recentes".

## Fatos verificados (T014)

Todo dado externo que a importação grava vira um **fato verificado**, com origem, data e confiança. É o que a IA da fase 3 vai consumir. Nada aqui usa LLM.

- **Tipos.** `RESULTADO` (partida com placar, em andamento ou encerrada), `CARTAO`, `PENALTI` (cobrança no jogo, T027) e `ESCALACAO` (formação, titulares e banco que o time usou no jogo, T029; cada fonte vale por si, sem comparação entre fontes, porque os nomes variam). `SUSPENSAO` e `LESAO_INFORMADA` já existem no modelo, para a fase 3.
- **Quais entram.** O resultado e todos os cartões de cada partida importada, inclusive os cartões do adversário e os do elenco que ainda esperam a revisão do nome do atleta. Partida que espera um nome não gera fato até ser importada. Coleta `INVALIDA` não gera nada.
- **Confiança, regra inicial** (`AtribuicaoDeConfianca`, sem verificação cruzada): fonte do tipo `OFICIAL` gera fato `OFICIAL`. Qualquer outra fonte gera `RUMOR`, **inclusive API esportiva**, até a fase 3 confirmar por várias fontes (`CONFIRMADO_POR_VARIAS`). Dado de fonte não oficial nunca sai como oficial.
- **Um fato por fonte.** A chave é a fonte, o tipo e o id do item na fonte. Reimportar atualiza o fato em vez de duplicar. Coleta mais antiga reimportada depois não faz o valor voltar no tempo. A mesma rodada vinda de duas fontes gera dois fatos; juntá-los é trabalho da verificação cruzada (T023).
- **Rastreabilidade.** O fato aponta para a coleta mais recente que o trouxe. A tabela `fato_coleta` guarda todas as coletas, então se vai do fato à `ColetaBruta` e da coleta aos fatos que dela saíram. O fato também guarda a partida e o item do sistema que alimentou (partida ou cartão), quando há um.
- **URL.** Só a parte pública é guardada: esquema, host e caminho. Query string, fragmento e credenciais saem (`UrlPublica`), porque é ali que vão chaves de API. Endereço que não é http(s) não é guardado.
- **Valor.** Os campos estruturados vêm como a fonte informou (nomes da fonte). Os times citados ficam ligados aos times do sistema, para o filtro por time.

API e telas:

- `GET /api/v1/fatos` (ANALISTA e GESTOR): filtros por tipo, time, confiança e período. O período usa a data da coleta, em dias de Brasília, com as duas pontas inclusas.
- `GET /api/v1/fatos/{id}`: o fato e as coletas que o trouxeram (só metadados e hash; o conteúdo bruto não sai pela API).
- `GET /api/v1/fatos/origens?item=...` (todos os perfis): o selo de origem de partidas e cartões (confiança, fonte e data, sem URL). Se várias fontes trouxeram o item, a tela mostra a de maior confiança.
- Tela **Fatos verificados** (`/fatos`). O selo de origem aparece no resultado da partida e nos cartões da partida.

## Painel de saúde das fontes (T019)

A tela `/fontes` é para o ANALISTA e o GESTOR. Para cada fonte, ela mostra:

- o status:
  - **ativa**;
  - **com falha**, quando a última coleta terminada falhou;
  - **pausada**;
- a última coleta com sucesso;
- a taxa de falha nos últimos 7 dias (`gf.ingestao.painel.janela-recente`);
- o tempo médio e o volume;
- a próxima coleta agendada.

Ações disponíveis:

- **Coletar de novo**: roda outra vez a janela de uma coleta. A coleta nova guarda `reexecucao_de` e a original continua como estava.
- **Pausar ou ativar** a fonte.
- **Resolver um conflito de fontes**, escolhendo a fonte certa. A decisão fica registrada; aplicar o valor é trabalho da T015/T023.
- Os **nomes em revisão** continuam em `/importacao`.

Toda ação vai para `acao_na_coleta`, com usuário e data.

Os conflitos (`coleta.conflito`) chegam a duas filas: a dos alertas e `gf.ingestao.conflitos.revisao`, que grava em `conflito_em_revisao`. O mesmo conflito, com a mesma partida, dado e valores, entra uma vez só.

Monitoramento:

- métricas `gf.ingestao.coleta` (tempo, com tags conector e resultado) e `gf.ingestao.coleta.bytes`, em `/actuator/metrics`, só para o GESTOR;
- logs da coleta com `correlationId` `coleta-<id>`.

## Conector da API-Football (ADR 0011)

- **Configuração da fonte:** conector `api-football`, com a liga e a temporada na URL (ex.: `https://v3.football.api-sports.io/fixtures?league=71&season=2026`; Série B = 72).
- **Chave:** variável `API_FOOTBALL_CHAVE`, nunca no repositório.
- **O que cada coleta traz:**
  - a temporada inteira (calendário e placares);
  - os cartões dos jogos já iniciados da rodada do jogo do clube;
  - a classificação oficial, conferida pela T015.
- **Expulsão por dois amarelos:** entra como dois amarelos. O vermelho que a API registra junto não é importado.
- **Plano gratuito:** só temporadas antigas e sem detalhes em lote. Com `API_FOOTBALL_DETALHES_EM_LOTE=false`, só busca os cartões do jogo do clube. Serve para desenvolver; a temporada em curso exige plano pago.

## Resultados e conferência da tabela (T015)

- **Coleta do resultado.** O horário de coleta pode ser depois do início do jogo, com antecedência negativa (até 7 dias; ex.: `-180` = 3 h depois). Partida adiada não tem essa coleta. Só os jogos do time do clube abrem janelas.
- **Resultado da fonte.** Entra sozinho no calendário, e uma correção de placar atualiza o jogo. `PartidaEncerrada` sai uma única vez por partida.
- **Lançamento manual.**
  - Fica marcado ("Lançamento manual") e não aparece como dado oficial.
  - Se a fonte traz o mesmo resultado final, ele passa a valer como importado.
  - Se traz outro, a política `gf.importacao.resultado-manual` decide:
    - `SINALIZAR`, o padrão: mantém o lançamento e abre um conflito de fontes (alerta e revisão);
    - `SOBRESCREVER`: aplica o resultado da fonte.
- **Classificação oficial.** Opcional no formato padrão (`classificacao`: time, posição, pontos e jogos), ela é comparada com a tabela calculada:
  - uma divergência nova vira o alerta "Fontes em conflito" para o ANALISTA, com as posições e os pontos diferentes, e aparece no painel de fontes (aba "Tabela");
  - a mesma divergência não alerta de novo;
  - quando as tabelas voltam a bater, ela é encerrada.

## Modelo de dados

- FonteDados: nome, tipo, URL, peso de confiança, modo de uso, ativa.
- ColetaBruta: fonte, conteúdo bruto, data e hora, status.
- FatoVerificado (`fato_verificado` + `fato_coleta`): tipo, chave na fonte, valor (JSON), descrição, nível de confiança, fonte, coleta mais recente, URL pública, data e hora da coleta, partida e item do sistema, times citados.

## Regra de ouro

A IA nunca escreve um número que não esteja no banco com fonte.

## Montar o clube pela fonte (T035)

O gestor escolhe a equipe na API-Football, a temporada e os campeonatos (tela "Montar pela fonte"). Para cada campeonato de pontos corridos, o sistema faz o seguinte:

- cria ou reaproveita a competição e a fonte;
- liga a competição e a equipe como escolha do gestor, sem passar pela revisão de nomes;
- lança o jogo do clube mais próximo de hoje e dispara a primeira coleta.

Essa coleta traz a temporada inteira. Os adversários com nome diferente do cadastro vão para a revisão do analista, como em qualquer coleta. Copas e campeonatos com fases ficam de fora até o formato padrão entender mata-mata.


## Elenco sugerido pela fonte (T036)

Com a equipe vinculada, a tela "Elenco pela fonte" (`/elenco/fonte`, aberta pela tela Elenco) mostra o elenco atual da equipe na API-Football: nome, número, setor (goleiro, defensor, meio-campista, atacante) e, quando a fonte tem, a data de nascimento da temporada escolhida. Nada entra sozinho no elenco:

- **Adicionar** cria o atleta com a posição e a data que o gestor confirma. Só goleiro vem sugerido; as outras posições a fonte não detalha, então o gestor escolhe. Data ausente na fonte, o gestor informa.
- **Ligar** serve para o atleta que já estava no elenco, cadastrado à mão, com nome idêntico (sem acento e caixa). Liga o id da fonte a ele, sem duplicar.
- Nos dois casos, o id do atleta na fonte fica ligado (`ATLETA`, escolha do gestor) em todas as fontes `api-football` do clube. Os cartões importados depois entram sem passar pela revisão de nomes, e um nome que já esperava revisão sai da fila.

Limites reais do plano grátis da API-Football, verificados em 09/12/2026: o elenco (`/players/squads`) é sempre o atual e não traz data de nascimento; as datas (`/players` por temporada) só saem de 2022 a 2024 e nas 3 primeiras páginas de 20 atletas. O que o plano recusa vira aviso na tela, e a lista aparece mesmo assim. As respostas, inclusive as recusas, ficam em cache por `gf.conectores.api-football.cache-do-catalogo`.

## Catálogo de fontes (T020)

Tela "Catálogo de fontes" (`/fontes/catalogo`), com a API em `/fontes`, `/fontes/catalogo` e `/fontes/catalogo/quem-adiciona`.

- **Quem adiciona:** a regra fica em `regra_catalogo_fontes`. Sem linha para o clube, vale `GESTOR_E_ANALISTA`. Só o GESTOR muda a regra, e ajustar peso e modo também é só do GESTOR. Pausar e ativar continua com o painel de fontes (T019).
- **Padrões por tipo:** o peso inicial vem de `gf.fontes.peso-padrao`: OFICIAL 0,95, API_ESPORTIVA 0,90, ESTATISTICA_ABERTA 0,60, IMPRENSA 0,40 e DEFINIDA_PELO_CLUBE 0,50. **Premissa em aberto, a validar com o analista.**
  - Peso vazio no cadastro assume o padrão do tipo.
  - Imprensa sempre nasce `SO_ALERTAR`, mesmo que outro modo seja pedido.
  - Fonte indicada pelo clube nasce `SO_ALERTAR`, salvo pedido explícito.
  - Os demais tipos nascem `ALIMENTA_RELATORIO`.
- **Conferência ao adicionar:** cada conector valida a URL (`ConectorDeFonte.verificarUrl`) antes de gravar.
  - `rss` baixa o endereço e exige um feed RSS ou Atom com ao menos um item. A leitura usa StAX, sem DTD nem entidade externa.
  - `api-football` exige `league` e `season` numéricos.
  - "Perfil oficial" em rede social só entra quando houver conector por API: o sistema não copia páginas.
- **Endereço seguro (`EnderecoDeFonte`):**
  - Só http e https, sem usuário e senha na URL, com até 500 caracteres.
  - Endereço interno é recusado: localhost, redes privadas, link-local, metadados de nuvem, nomes sem domínio, `.local` e `.internal`. A checagem vale para o nome e também para os IPs resolvidos.
  - O RSS não segue redirecionamento e tem limite de tamanho (`gf.conectores.rss.*`). Em teste, `hosts-liberados` libera o servidor local.
- **Termos de uso:** adicionar exige `direitoDeColetaConfirmado`. A tela avisa que só há coleta por API ou feed. São gravados quem adicionou e quando (`adicionada_por`, `direito_confirmado_em`), e a lista mostra "Adicionada por".

## Fatos extraídos de texto (T022)

Fontes de texto livre (hoje, feeds RSS e Atom) passam pela extração:

1. A coleta do feed termina e o processador `extracao-textos` lê os itens (título, resumo ou corpo sem HTML, link, data). Cada item entra uma vez por fonte em `texto_coletado`, como PENDENTE. No máximo `gf.extracao.itens-por-coleta` por coleta.
2. O `ExtratorDeFatos` manda cada texto ao serviço de IA (`extrair-fatos`). O serviço só aceita fato com trecho copiado do texto; o back-end ainda descarta fato sem trecho, sem atleta nem time, ou de tipo fora da lista.
3. Tipos: `LESAO_INFORMADA`, `SUSPENSAO`, `RETORNO`, `PROVAVEL_ESCALACAO` e `MUDANCA_TATICA`. O valor do fato guarda atleta e time como o texto escreveu, o dado (formação, escalação), o trecho (até 300 caracteres, evidência interna, nunca republicado), a certeza, o título da matéria, a data de publicação e a versão do prompt. A URL do fato é a da matéria.
4. Confiança: a da fonte. Fato especulado no texto ("deve", "é dúvida") é sempre RUMOR. A promoção por fontes independentes é da T023.
5. Nomes: times pela reconciliação (`NomesCitados`); atletas só do próprio clube, contra o elenco. Ambíguo fica PENDENTE na Revisão de nomes, nunca ligado por palpite.
6. Depois da extração o texto é apagado. Situações: `EXTRAIDO`, `SEM_FATO`, `FALHOU` (resposta rejeitada ou IA fora do ar por `gf.extracao.max-tentativas` rodadas).

## Verificação cruzada (T023)

A regra é determinística e fica no domínio (`VerificacaoCruzada`), sem LLM. Cada fato tem um **assunto** (`AssuntoDoFato`) e um **sentido**; fatos com o mesmo assunto são comparados entre si sempre que um deles é gravado ou uma fonte muda.

| Assunto | Exemplo | Sentidos opostos |
|---|---|---|
| Único (`partida:`, `cartao:`, `penalti:`) | placar de uma partida; o resultado de uma cobrança de pênalti (partida, time e minuto) | qualquer valor diferente |
| Disponibilidade (`atleta:<id>` ou nome + time) | lesão, suspensão, retorno | disponível × indisponível |
| Livre (`escalacao:`, `tatica:`) | provável escalação | nunca (só confirma) |

Confiança de cada fato:

1. Fonte `OFICIAL` (ativa): `OFICIAL`.
2. Duas ou mais origens independentes no mesmo sentido, com soma dos pesos (o maior peso de cada origem) de pelo menos `gf.verificacao.peso-minimo`: `CONFIRMADO_POR_VARIAS`.
3. O resto, e todo fato especulado: `RUMOR`.

Situação do fato:

- `VIGENTE`: nenhuma fonte ativa diz o contrário.
- `EM_CONFLITO`: há fatos em sentidos opostos e nenhum lado é oficial. Gera o evento `verificacao.fatos-em-conflito` e o alerta `FONTES_EM_CONFLITO` ao ANALISTA (sem motivo clínico: só "disponível" ou "indisponível").
- `CONTESTADO`: o outro lado tem fonte oficial; o fato vira `RUMOR`.
- `SUBSTITUIDO`: a mesma fonte publicou algo mais novo sobre o assunto, mais de `gf.verificacao.janela` depois. O fato fica, com o histórico e o id do que o substituiu.

Fonte desativada (ou alterada no catálogo) não apaga fatos: eles ficam com `reavaliar`, deixam de contar para os outros e o assunto é reavaliado. Toda mudança fica em `fato_historico` (REGISTRADO, ATUALIZADO, REAVALIADO, FONTE) e aparece no detalhe do fato (`GET /fatos/{id}`), junto com as outras fontes do mesmo assunto.

Selos do relatório (`SeloDoRelatorio`): **Confirmado oficial** (OFICIAL e vigente), **Imprensa** (CONFIRMADO_POR_VARIAS e vigente) e **Não confirmado** (o resto, inclusive qualquer fato em conflito, contestado ou substituído).

Decisões em aberto (valores padrão configuráveis, a confirmar com o ANALISTA): `gf.verificacao.janela` = 7 dias (`VERIFICACAO_JANELA`) e `gf.verificacao.peso-minimo` = 0,80 (`VERIFICACAO_PESO_MINIMO`).

Limite conhecido: fatos gravados antes da V23 ganharam assunto só para resultado e cartão; os demais entram na verificação quando forem coletados de novo.
