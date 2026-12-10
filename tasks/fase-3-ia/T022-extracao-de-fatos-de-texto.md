# T022 · Extração de fatos a partir de texto

- **Fase:** 3
- **Depende de:** T020, T021
- **Status:** concluída (falta o CI verde e a rodada do golden set com o LLM real)

## Contexto

Fontes de imprensa e páginas de clube entregam texto livre. A IA transforma esse texto em dados estruturados (lesionados, suspensos, provável escalação), sem inventar.

## Objetivo

Extrair fatos estruturados de textos coletados, mantendo a origem de cada um.

## Escopo

- Tipos de fato extraídos: lesão informada, suspensão, retorno, provável escalação, declaração de técnico sobre mudança tática.
- Entrada: ColetaBruta de texto (RSS, página autorizada). Saída: lista de fatos candidatos com tipo, atleta ou time, valor, trecho de origem e data.
- Cada fato candidato guarda o **trecho do texto** que o sustenta e a URL da fonte. Fato sem trecho de origem é descartado.
- Reconciliar atletas e times extraídos com a tabela de equivalências (T013). Ambiguidade vai para revisão do ANALISTA.
- Todo fato extraído de fonte não oficial entra como RUMOR (a promoção é da T023).
- O LLM só extrai o que está no texto. Instrução explícita para responder "sem fato" quando não houver, em vez de supor.
- Citações de texto de terceiros: guardar trecho curto apenas como evidência interna, sem republicar o artigo.

## Fora de escopo

- Verificação cruzada (T023), relatório.

## Critérios de aceite

- [x] Um conjunto de notícias de teste gera os fatos esperados, com trecho e URL.
- [x] Texto sem informação relevante não gera fato inventado.
- [x] Todo fato extraído de imprensa nasce como RUMOR.
- [x] Nome ambíguo de atleta vai para revisão, não é ligado por palpite.
- [x] O golden set da T021 inclui casos de extração e passa.

## Testes

- Golden set com notícias reais anonimizadas ou sintéticas: com fato, sem fato, ambíguo e contraditório.
- Unitários da validação do fato extraído (trecho obrigatório, tipos permitidos).

## Definição de pronto

Critérios marcados e taxa de acerto no golden set registrada.

## Notas de implementação

- Módulo `extracao` no back-end. Cada item novo de feed RSS/Atom (conector `rss`) vira um `texto_coletado` pendente (uma vez por fonte, pela chave do guid ou link). O `ExtratorDeFatos` chama a IA fora de transação, a cada `gf.extracao.agendador.intervalo`, e grava os fatos pelo `RegistroDeFatos.registrarDoTexto`, com a URL da matéria. O texto é apagado depois da extração (sucesso ou falha); ficam título, URL, situação, versão do prompt e o trecho curto (até 300 caracteres) no valor do fato.
- Confiança: a da fonte (`AtribuicaoDeConfianca`); o fato que o texto só especula (`certeza = ESPECULADO`) é RUMOR mesmo vindo de fonte oficial.
- Nomes: o time passa pela reconciliação da importação (`NomesCitados`, chave `texto:<nome normalizado>`); o atleta só é comparado com o elenco quando o time é o do próprio clube. Nome não idêntico e único fica PENDENTE na Revisão de nomes.
- IA fora do ar ou mal configurada: o texto espera até `gf.extracao.max-tentativas` rodadas; resposta rejeitada pelo serviço (trecho inventado etc.) vira FALHOU.
- "Página autorizada" ainda não tem conector: hoje só RSS entra na extração. O conector de página fica para quando houver uma fonte que o autorize.
- Golden set (prompt `extrair-fatos@v2`): 12/12 casos com o LLM simulado (com fato, sem fato, nomes parecidos, contraditório, mudança tática e escalação, instrução escondida, trecho inventado, formato quebrado). A taxa de acerto com o modelo real ainda não foi medida: depende da credencial e da decisão do modelo (ADR 0013).
