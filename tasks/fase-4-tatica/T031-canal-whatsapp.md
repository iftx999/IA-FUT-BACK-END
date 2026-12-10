# T031 · Canal WhatsApp

- **Fase:** 4
- **Depende de:** T018
- **Status:** concluída (falta o CI verde, a contratação da Meta e a tarifa oficial em reais, ADR 0016)

## Contexto

WhatsApp é canal opcional de notificação. Envolve consentimento, modelos aprovados e custo por mensagem. **Decisão em aberto:** o canal prioritário (app, e-mail ou WhatsApp).

## Objetivo

Enviar alertas e o resumo do relatório por WhatsApp para quem optar por esse canal.

## Escopo

- Integração com a WhatsApp Business API (ou provedor homologado), atrás de uma porta de canal de notificação. Trocar de provedor não deve mexer no motor de alertas.
- Consentimento explícito (opt-in) do usuário, com registro de data e como foi dado. Possibilidade de sair a qualquer momento.
- Mensagens iniciadas pela empresa usam modelos aprovados. Mapear cada tipo de alerta a um modelo.
- Conteúdo respeita as regras de privacidade: alerta de lesão só com status e nunca com dado clínico. Resumo do relatório leva link para a tela, sem trazer o relatório inteiro.
- Preferências por usuário (tipos de alerta no WhatsApp) na mesma tela da T010.
- Controle de custo: limite de mensagens por clube e por dia, com aviso ao GESTOR ao chegar perto.
- Segredos e números de telefone protegidos, telefone mascarado nas telas e logs.

## Fora de escopo

- Conversa bidirecional com a IA, Telegram, push móvel.

## Critérios de aceite

- [x] Só usuários com opt-in recebem mensagens.
- [x] Sair do canal interrompe os envios imediatamente.
- [x] Alerta de lesão enviado não contém dado clínico.
- [x] O limite de mensagens bloqueia o envio e avisa o GESTOR.
- [x] Falha de entrega é registrada e não derruba o motor de alertas.

## Testes

- Integração com o provedor simulado: opt-in, envio, falha, limite.
- Teste que varre o texto dos modelos e confirma ausência de dado clínico.

## Definição de pronto

Critérios marcados e ADR do provedor e dos custos registrado.

## Notas da implementação

- Funcionamento completo em `docs/05-notificacoes.md`; provedor e custos na ADR 0016; textos em `docs/whatsapp-modelos.md`.
- Porta `CanalWhatsapp`, adaptador `CanalWhatsappMeta`. O motor de alertas só recebe quem tem consentimento: não conhece o provedor.
- O consentimento é conferido antes de cada mensagem. Uma mensagem que já está sendo entregue ao provedor no instante da saída ainda pode chegar.
- **Premissas, ajustáveis:** 200 mensagens por clube e por dia (contam os códigos), aviso em 80%, código de 6 números válido por 10 minutos, 5 tentativas. Nenhum alerta vem marcado no WhatsApp.
- **Limites:** o WhatsApp real nunca foi usado; os modelos dependem da aprovação da Meta; a tarifa no Brasil não foi confirmada; o texto da autorização precisa do jurídico.
- Testes: `TelefoneTest`, `ModeloDeMensagemTest` (dado clínico e documento em dia), `CanalWhatsappMetaTest`, `WhatsappIT`, `preferencias.spec` e o ponta a ponta `e2e/whatsapp.spec.ts`.
