# Notificações

O sistema avisa cada perfil do que importa para ele, com prioridade e sem repetição.

## Alertas

| Alerta | Gatilho | Destinatário | Prioridade | Fase |
|---|---|---|---|---|
| Pendurado | Atleta a um amarelo da suspensão, do seu time ou do adversário | Comissão técnica, gestor | Atenção | 1 |
| Suspensão confirmada | Súmula ou STJD publicam vermelho ou suspensão por acúmulo | Comissão técnica, gestor | Crítico | 1 |
| Lesão e retorno | Nova lesão, previsão de retorno ou liberação | Médico, comissão (só status) | Crítico ou informativo | 1 |
| Fadiga | Minutos acumulados, jogos em sequência, intervalo curto ou carga acima do limite | Preparação física, comissão técnica | Atenção ou crítico | 2 |
| Falha de coleta e fontes em conflito | Fonte fora do ar, erro repetido ou dado divergente | Analista | Atenção | 2 |
| Escalação | Escalação provável do adversário muda, ou sua escalação perde um atleta | Comissão técnica | Atenção | 3 e 4 |
| Relatório pronto e atualizado | Análise do próximo confronto gerada ou revisada | Comissão técnica, gestor | Informativo | 3 |

## Regras de entrega

- Canais: painel interno, e-mail, push no app e, como opção, WhatsApp. A fase 1 entrega painel e e-mail.
- Cada usuário configura quais alertas recebe e por qual canal.
- Três prioridades (crítico, atenção, informativo) e horário silencioso para os não críticos.
- Alertas agrupados, sem duplicidade, com confirmação de leitura.
- Notificação de lesão traz só o status ("indisponível") e a previsão de retorno em nível de data. O detalhe clínico exige acesso ao módulo médico.
- Alertas de fadiga mostram o motivo da regra (por exemplo, "4 jogos em 11 dias").

## Fadiga e cartões

- Fadiga começa com regras transparentes e configuráveis. Um modelo preditivo só entra depois que a comissão confiar nas regras. Os limites padrão são definidos com a preparação física.
- O controle de cartões usa a regra de suspensão por acúmulo de amarelos (padrão de três, configurável por competição) e avisa antes do jogo em que o atleta fica pendurado.

## Evolução técnica

- Fase 1: motor de alertas síncrono dentro do monólito, com ponto de extensão (ADR 0007).
- Fase 2 (feito, T018, ADR 0010): consumo de eventos pela fila, com caixa de saída no banco. Eventos:
  - `disciplina.situacao-alterada` (o `CartaoRegistrado`);
  - `medico.lesao-alterada`;
  - `fadiga.nivel-alterado`;
  - `coleta.falhou`;
  - `coleta.conflito`.

  A deduplicação fica no banco, sem Redis.

### Alertas da fase 2 (T018)

| Alerta | Quando sai | Uma vez por | Configuração |
|---|---|---|---|
| Fadiga | O atleta sobe de nível e chega ao mínimo. A mensagem é o motivo das regras. | Mudança de nível: continuar em alta não avisa de novo. | `gf.alertas.fadiga.nivel-minimo` (`ALTA`; `MEDIA` para avisar antes) |
| Falha de coleta | Uma coleta da fonte falha depois de todas as novas tentativas. | Sequência de falhas: um alerta até uma coleta da fonte dar certo. | `gf.alertas.coleta.falhas-seguidas` (1) |
| Fontes em conflito | Um dado da partida diverge entre fontes ou com a tabela oficial. | Partida, dado e valores. | Quem detecta é a verificação dos dados coletados (a fazer). |

Destinatários e prioridade padrão seguem a tabela acima, sempre com prioridade "atenção". O gestor muda em `/api/v1/alertas/regras/{tipo}`. A fadiga é reavaliada em três momentos:
- depois de cada lançamento de carga ou de minutos;
- quando as regras mudam;
- a cada `gf.fadiga.monitor.intervalo` (1 h).

Tocar num alerta de fadiga abre a página de carga do atleta.

### Alerta de escalação (T029)

Sai quando muda a formação ou algum titular da escalação provável do próximo adversário. Vai para a comissão técnica, com prioridade "atenção", uma vez por mudança. Diz quem entra, quem sai e a formação nova, nunca o motivo da saída. Tocar abre o campo já no adversário. A outra metade da linha da tabela ("sua escalação perde um atleta") ainda não existe.

### Alertas do relatório automático (T026)

| Alerta | Quando sai | Uma vez por | Para |
|---|---|---|---|
| Relatório do adversário pronto | O relatório inicial do próximo jogo é publicado. Resumo e link. | Relatório | Comissão técnica, gestor (informativo) |
| Relatório do adversário atualizado | Uma revisão (48 h, 24 h, 2 h antes) muda algum item. Lista o que mudou. | Relatório | Comissão técnica, gestor (informativo) |
| Pendência no relatório automático | Não há próximo jogo cadastrado, ou uma etapa falhou ou esgotou as tentativas. | Ciclo e motivo | Analista (atenção) |

Eventos: `adversario.relatorio-publicado` e `adversario.relatorio-pendente`. A notificação tem `link` (caminho do app), que o sino e o e-mail usam.

## Canal WhatsApp (T031)

Canal opcional, pela API oficial da Meta (ADR 0016). Sem os segredos do ambiente, fica desligado e a tela avisa.

**Entrar:** em Preferências de notificação, o usuário informa o celular, aceita a autorização e confirma um código recebido no próprio WhatsApp. Só então o número vale: um número digitado errado nunca recebe alerta. Depois, ele marca quais alertas quer; nenhum vem marcado. Ficam registrados a data, a versão do texto aceito e a forma (`whatsapp_consentimento`).

**Sair:** pela tela ou respondendo SAIR (também PARAR, STOP ou CANCELAR). Vale na hora, porque o consentimento é conferido antes de cada mensagem, inclusive das que já estavam na fila. O número é descartado e ficam só os quatro últimos dígitos.

**O que é enviado:** um modelo por tipo de alerta, em `docs/whatsapp-modelos.md`. Lesão traz só disponibilidade e previsão de retorno. O relatório leva o resumo e o link. Motivo da fadiga, mudanças do relatório e erro de coleta ficam no app.

**Limite:** `WHATSAPP_LIMITE_DIARIO` mensagens por clube e por dia (padrão provisório: 200), contando os códigos. O gestor recebe um aviso em 80% e outro quando acaba. As mensagens acima do limite não saem depois.

**Falhas:** cada mensagem tem registro em `whatsapp_envio`, sem número nem texto: enviada, entregue, lida, falhou (com o código do provedor), bloqueada ou cancelada. Falha passageira é tentada até 5 vezes. Alerta que não saiu aparece no painel, mesmo para quem escolheu só WhatsApp. Nada disso para o motor de alertas.

**Retorno da Meta:** `/api/v1/whatsapp/webhook` é público, mas só aceita corpo assinado com o segredo do aplicativo. Mensagens que não sejam pedido de saída são ignoradas e não são guardadas.

**Horário silencioso:** vale como no e-mail. Alertas críticos furam o silêncio.

**Local:** `node frontend/e2e/whatsapp-local.mjs` finge ser a Meta na porta 8092. Use as variáveis `WHATSAPP_*` do job `e2e` do CI. O código aparece em `http://localhost:8092/mensagens?para=%2B55...`.
