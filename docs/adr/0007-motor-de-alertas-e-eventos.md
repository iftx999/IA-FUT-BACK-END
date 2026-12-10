# ADR 0007 · Motor de alertas síncrono com ponto de extensão para eventos

- **Data:** 2026-12-07
- **Status:** aceita; a parte síncrona foi substituída pela ADR 0010 (alertas por evento, T018)

## Contexto

A T010 pede alertas de pendurado, suspensão, lesão e retorno na fase 1, sem fila de eventos (ela só chega na fase 2), e que seja fácil trocar a chamada síncrona por evento depois. Os alertas precisam sair sem duplicidade, respeitar preferências e horário silencioso, e nunca carregar dado clínico.

## Decisão

- **Fatos, não entidades.** Os módulos de origem publicam eventos de aplicação pequenos, já sem dado clínico: `SituacaoDisciplinarAlterada` (disciplina, ao lançar o cartão que muda o estado do atleta) e `LesaoAlterada` (médico: atleta, situação, previsão de retorno). Eles são os mesmos eventos que a fase 2 publica na fila (`CartaoRegistrado`, `LesaoAlterada`).
- **Ponto de extensão.** `OuvinteDeFatos` (módulo `alertas`) traduz cada evento num `Fato` e chama `AlertaServico.registrar(fato)`. Na fase 1 ele é um `@EventListener` síncrono, na mesma transação de quem produziu o fato: o alerta existe se e só se o cartão ou a lesão existem. Na fase 2 o ouvinte é trocado por um consumidor da fila que chama o mesmo `AlertaServico.registrar` dentro de `ContextoDeClube.executarComo(clubeId, ...)`. O `MotorDeAlertas` (domínio puro) e as regras não mudam.
- **Deduplicação no banco.** Cada fato tem uma chave (tipo, atleta, id do fato). A tabela `notificacao` tem `UNIQUE (usuario_id, chave)` e o motor pula quem já recebeu. Isso já cobre a entrega "pelo menos uma vez" de uma fila. Na fase 2 a T018 decide se precisa de Redis.
- **E-mail por caixa de saída.** A notificação guarda quando o e-mail pode sair (`email_enviar_em`: agora, ou o fim do horário silencioso para alertas não críticos). Depois do commit, um despacho assíncrono manda os vencidos, um e-mail por usuário com os alertas agrupados por tipo. Um agendamento (`gf.alertas.email.intervalo`) pega os adiados e as falhas, até `gf.alertas.email.maximo-tentativas`. A busca usa `FOR UPDATE SKIP LOCKED`, então mais de uma instância não manda o mesmo e-mail. Para saber quais clubes têm e-mail vencido sem contexto de clube, existe a função `alertas_clubes_com_email_devido` (`SECURITY DEFINER`, devolve só ids).
- **Regras por clube.** Sem regra gravada vale a tabela da T010 (`RegraAlerta.padrao`). O gestor pode mudar prioridade e destinatários, ou desligar um tipo (`/api/v1/alertas/regras`).

## Consequências

- Uma falha no motor desfaz o lançamento do cartão ou da lesão na fase 1. É o comportamento desejado enquanto tudo roda no mesmo processo. Com a fila, o fato fica gravado e o alerta é reprocessado.
- Sem servidor de e-mail configurado (`SPRING_MAIL_HOST`), os alertas vão só para o painel. Em desenvolvimento, o Mailpit do `docker-compose` recebe tudo em http://localhost:8025.
