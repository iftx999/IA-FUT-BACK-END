# T010 · Alertas e notificações básicos

- **Fase:** 1
- **Depende de:** T007, T008
- **Status:** em andamento (falta o CI verde)

## Contexto

Cada perfil deve ser avisado do que importa para ele, com prioridade e sem repetição. Na fase 1 não há fila de eventos: o motor de alertas roda de forma síncrona dentro do monólito.

## Objetivo

Gerar e entregar alertas de pendurado, suspensão e lesão, com preferências por usuário.

## Escopo

- Entidades RegraAlerta, Notificacao e PreferenciaNotificacao (ver `docs/02-modelo-de-dados.md`).
- Alertas desta tarefa e seus destinatários:

| Alerta | Gatilho | Destinatários | Prioridade |
|---|---|---|---|
| Pendurado | Atleta fica a um amarelo da suspensão | COMISSAO_TECNICA, GESTOR | Atenção |
| Suspensão confirmada | Atleta passa a SUSPENSO | COMISSAO_TECNICA, GESTOR | Crítico |
| Lesão | Nova lesão registrada | MEDICO, COMISSAO_TECNICA (só status) | Crítico |
| Retorno | Lesão liberada ou em retorno | MEDICO, COMISSAO_TECNICA (só status) | Informativo |

- Ponto de extensão no domínio: um serviço que recebe fatos (cartão registrado, lesão alterada) e aplica as regras de alerta. Deve ser fácil trocar a chamada síncrona por evento na fase 2.
- Canais da fase 1: painel interno (sino com contador) e e-mail.
- Três prioridades (CRÍTICO, ATENÇÃO, INFORMATIVO) e horário silencioso para as não críticas, configurável por usuário.
- Deduplicação: o mesmo alerta para o mesmo atleta e fato não é enviado duas vezes. Agrupar alertas parecidos.
- Confirmação de leitura.
- Notificação de lesão carrega só o status do atleta ("indisponível") e a previsão de retorno em nível de data. Nunca diagnóstico nem detalhe clínico.
- Tela de preferências: o usuário escolhe quais alertas recebe e por qual canal.

## Fora de escopo

- Alertas de fadiga, escalação do adversário e relatório pronto (fases 2 e 3), push móvel, WhatsApp, Telegram.

## Critérios de aceite

- [x] Lançar o amarelo que deixa o atleta pendurado gera um alerta de atenção para os destinatários corretos.
- [x] Lançar suspensão ou lesão gera alerta crítico, ignorando o horário silencioso.
- [x] O mesmo fato não gera alerta duplicado.
- [x] O conteúdo do alerta de lesão não contém nenhum dado clínico.
- [x] O usuário desliga um tipo de alerta nas preferências e deixa de recebê-lo.
- [x] O sino mostra os não lidos e a leitura é registrada.

## Testes

- Unitários das regras de alerta (tabela de casos por gatilho, destinatário e prioridade).
- Integração: geração, deduplicação, preferências, horário silencioso e envio de e-mail (servidor de e-mail de teste).
- Teste que varre o texto do alerta de lesão e confirma ausência de campos clínicos.

## Definição de pronto

Critérios marcados e a troca para evento assíncrona anotada como ponto de extensão em um ADR curto.

## Notas da implementação

- Módulo `alertas`. Disciplina publica `SituacaoDisciplinarAlterada` e o médico publica `LesaoAlterada`. O `OuvinteDeFatos` traduz cada evento num `Fato` e chama `AlertaServico.registrar`, de forma síncrona e na mesma transação. A troca por fila está no ADR 0007.
- Destinatários e prioridades seguem a tabela acima (`RegraAlerta.padrao`). O GESTOR pode mudar a regra do clube ou desligá-la em `/api/v1/alertas/regras` (por ora só pela API, sem tela).
- Deduplicação: `UNIQUE (usuario_id, chave)`, com chave = tipo + atleta + id do fato (cartão ou lesão).
- Agrupamento: um e-mail por usuário, com os alertas vencidos agrupados por tipo. O painel agrupa por dia.
- E-mail por caixa de saída: sai depois do commit, de forma assíncrona. O agendamento manda os adiados pelo horário silencioso e reenvia as falhas. Desenvolvimento usa o Mailpit (`docker compose up`, caixa em http://localhost:8025). Sem `SPRING_MAIL_HOST`, os alertas vão só para o painel.
- Retorno: ao passar a lesão para EM_RETORNO e de novo ao liberá-la. A chave inclui o id da lesão e o tipo, então o segundo passo gera um alerta só se a situação mudar de fato. Voltar de EM_RETORNO para ATIVA não gera alerta (premissa).
- Configuração (valores padrão escolhidos, ajustáveis por ambiente):
  - Preferência padrão: painel e e-mail ligados para todos os tipos do perfil.
  - `gf.alertas.email.intervalo` (`ALERTAS_EMAIL_INTERVALO`, padrão PT1M).
  - `gf.alertas.email.maximo-tentativas` (`ALERTAS_EMAIL_TENTATIVAS`, padrão 5).
  - `gf.alertas.email.remetente` e `gf.alertas.url-do-app` (links do e-mail).
  - Intervalo de atualização do sino: 60 s (`INTERVALO_DO_SINO_MS`).
