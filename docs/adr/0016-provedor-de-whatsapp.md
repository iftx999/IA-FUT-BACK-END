# ADR 0016 · Provedor de WhatsApp e custos

- **Data:** 2026-12-10
- **Status:** proposta (falta o responsável contratar, aprovar os modelos e definir o limite)

## Contexto

A T031 pede o WhatsApp como canal opcional de alertas, com consentimento, modelos aprovados e controle de custo. O provedor precisa ser trocável.

## Decisão

Usar a **API oficial da Meta (WhatsApp Cloud API)**, sem intermediário, atrás da porta `CanalWhatsapp`. Um provedor homologado (BSP) seria outro adaptador: motor de alertas, consentimento e limite não mudam.

| Opção | A favor | Contra |
|---|---|---|
| Meta direto (escolhida) | Sem taxa de intermediário, documentação pública, menos um terceiro com o telefone das pessoas | Cadastro da empresa e aprovação dos modelos ficam por nossa conta |
| BSP (Twilio, Zenvia e outros) | Suporte e cadastro assistido | Taxa própria além da cobrança da Meta, e mais um operador de dados pessoais |
| Bibliotecas não oficiais | Sem cadastro | Violam os termos do WhatsApp: descartadas |

## Custos

Regras lidas na documentação da Meta em 10/12/2026:

- a cobrança é por mensagem **entregue**, conforme a categoria e o país de quem recebe;
- os alertas usam a categoria utilidade e o código usa autenticação; as duas têm desconto por volume;
- utilidade enviada até 24 h depois de uma mensagem do usuário não é cobrada;
- há tabela em reais para o Brasil.

**O valor por mensagem no Brasil não foi confirmado:** a página só aponta para um arquivo de tarifas que não foi possível ler, e os números de terceiros divergem. Confira a tabela oficial em reais antes de contratar.

Para estimar o teto mensal de um clube: `limite diário × 30 × tarifa de utilidade`. Com o padrão provisório de 200 mensagens por dia, são até 6.000 mensagens por mês.

O limite conta mensagens **aceitas** pela Meta, inclusive códigos. Ele é um pouco mais rígido que a cobrança, que só considera as entregues.

## Consequências

- O telefone passa pela Meta. O texto da autorização diz isso, e o jurídico do clube precisa validar o texto e o contrato de tratamento de dados.
- O telefone fica cifrado no banco com `WHATSAPP_CHAVE_DOS_DADOS`. Trocar a chave torna ilegíveis os números gravados: é preciso encerrar os consentimentos abertos antes.
- Um número da plataforma atende todos os clubes. Número por clube exigiria credenciais por clube.

## Para ligar em produção

1. Criar a conta comercial, o número e o aplicativo na Meta.
2. Cadastrar os modelos de `docs/whatsapp-modelos.md` e esperar a aprovação.
3. Cadastrar o webhook `https://<api>/api/v1/whatsapp/webhook`, no campo `messages`.
4. Definir `WHATSAPP_NUMERO_ID`, `WHATSAPP_TOKEN`, `WHATSAPP_SEGREDO_DO_APP`, `WHATSAPP_TOKEN_DE_VERIFICACAO` e `WHATSAPP_CHAVE_DOS_DADOS`. Sem os cinco, o canal fica desligado.

## Fontes

- [Preços](https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing)
- [Modelos](https://developers.facebook.com/documentation/business-messaging/whatsapp/templates/overview)
- [Webhook e assinatura](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/create-webhook-endpoint)
