# ADR 0010 · Alertas por evento, caixa de saída e deduplicação no banco

- **Data:** 2026-12-08
- **Status:** aceita (substitui a parte síncrona da ADR 0007)

## Contexto

A T018 pede que o motor de alertas deixe a chamada síncrona da fase 1 (ADR 0007) e passe a consumir eventos da fila (RabbitMQ, ADR 0008). Ela também traz três alertas novos: fadiga, falha de coleta e fontes em conflito. Os requisitos são:

- nenhum alerta pode se perder na troca;
- reprocessar um evento não pode duplicar alerta;
- a tarefa pede uma decisão sobre usar Redis ou o banco para a deduplicação.

Há três dificuldades:

- **Ponte para a fila.** Disciplina e médico publicavam eventos só dentro do processo. Mandar direto para o broker dentro da transação permite perder o evento (commit sem envio) ou mandar evento de fato desfeito (envio sem commit).
- **Fadiga sem mudança gravada.** A fadiga é calculada na consulta (T017). Nada no banco muda quando um atleta "passa a" fadiga alta, e a mudança pode vir só da passagem do tempo.
- **Falhas repetidas.** Uma fonte fora do ar falha em toda coleta, e o analista deve receber um alerta só.

## Opções consideradas

1. **Publicar no broker depois do commit, sem registro.** É simples, mas um processo que cai entre o commit e o envio perde o alerta.
2. **Caixa de saída (outbox) no banco.** O evento é gravado na mesma transação do fato e publicado depois do commit. O que não foi confirmado é publicado de novo. Custa uma tabela e um agendador.
3. **Deduplicação no Redis** (chave com expiração). É mais uma peça de infraestrutura, e a garantia acaba quando a chave expira.
4. **Deduplicação no banco.** Usa a `UNIQUE (usuario_id, chave)` da notificação, que já existia, mais o registro de eventos processados por consumidor da T012. Tudo fica na transação do alerta.

## Decisão

Ficamos com as opções 2 e 4. **Não há Redis.**

- **Eventos de integração.** Um evento que sai do processo implementa `EventoDeIntegracao`, com um nome estável:
  - `disciplina.situacao-alterada`, o `CartaoRegistrado` da tarefa;
  - `medico.lesao-alterada`;
  - `fadiga.nivel-alterado`.

  O `PublicadorDeEventos` grava esses eventos em `evento_saida`, na transação de quem publica. Depois do commit, a `CaixaDeSaida` manda o JSON para a exchange `gf.eventos`. A chave de roteamento é o nome; o `messageId` é o id do evento. Ela espera a confirmação do broker e marca `publicado_em`. Um agendador (`gf.eventos.intervalo`) publica de novo o que ficou sem confirmação há mais de `gf.eventos.republicar-apos`. Assim, o evento existe se e só se o fato existe, e a entrega é "pelo menos uma vez".
- **Tipos de mensagem.** Cada módulo registra os seus como `TipoDeMensagem` (nome e classe). O conversor JSON é um só, no módulo compartilhado, e aceita só os tipos registrados.
- **Consumo.** Os alertas leem três filas: `gf.alertas.eventos` (ligada a `gf.eventos`), `gf.ingestao.falhas` (`ColetaFalhou`) e `gf.ingestao.conflitos` (`ConflitoDeFontes`). O `ReceptorDeEventos` traduz o evento em `Fato` e chama o mesmo `AlertaServico.registrar` da fase 1, no contexto do clube e numa transação só. O `MotorDeAlertas` e as regras não mudaram. O `OuvinteDeFatos` síncrono foi removido.
- **Idempotência em duas camadas, no banco.**
  - O registro `evento_processado` (consumidor `alertas`, id do evento) pula a reentrega da mesma mensagem.
  - A chave do fato pula a mesma ocorrência vinda em outro evento, por exemplo uma cópia republicada ou o mesmo conflito detectado de novo.
- **Fadiga.** O `MonitorDeFadiga` reavalia o elenco na data de hoje e compara com o último nível conhecido (`fadiga_atleta`). Ele publica `FadigaAlterada` só quando o nível muda. Roda em quatro situações:
  - depois do commit de carga;
  - depois do commit de minutos;
  - depois do commit de regras;
  - a cada `gf.fadiga.monitor.intervalo`, porque a janela anda com o tempo.

  Um *advisory lock* por clube evita duas reavaliações simultâneas. O alerta sai quando o atleta sobe e chega a `gf.alertas.fadiga.nivel-minimo` (alta, por padrão). Quem continua em fadiga alta não é avisado de novo.
- **Falha de coleta.** Um alerta por sequência de falhas da fonte. A chave é a primeira coleta que falhou depois da última que deu certo. O alerta sai a partir de `gf.alertas.coleta.falhas-seguidas` falhas (1, porque cada coleta já esgotou as novas tentativas).
- **Fontes em conflito.** A chave é a partida, o dado e os valores. Quem detecta o conflito é a verificação dos dados coletados, que ainda não existe. Por ora, o contrato do evento e o consumo estão prontos e testados com mensagem publicada direto na fila.

## Consequências

- **Transação do fato.** Uma falha no motor de alertas não desfaz mais o cartão ou a lesão. O evento fica na fila, que tenta de novo e, esgotadas as tentativas, manda para `gf.alertas.eventos.dlq`.
- **Atraso.** O alerta chega alguns milissegundos depois da resposta HTTP. Nos testes, `FilaDeEventos.aguardarAlertas` espera a caixa de saída esvaziar.
- **Migração.** Os alertas da fase 1 eram gravados na mesma transação do fato, então não havia alerta pendente para migrar. Daqui em diante, o que não chegou ao broker fica em `evento_saida` e é publicado pelo agendador.
- **Crescimento das tabelas.** `evento_saida` e `evento_processado` crescem com o uso. A limpeza dos registros antigos fica para quando o volume pedir.
- **Prioridade da fadiga.** O alerta de fadiga sai como "atenção" por padrão; o gestor pode subir para crítico na regra do clube. Crítico ignora o horário silencioso.
