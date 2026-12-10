# Modelos de mensagem do WhatsApp (T031)

O WhatsApp só aceita mensagem iniciada pela empresa a partir de um **modelo aprovado**. Cadastre os modelos abaixo no gerenciador do WhatsApp da Meta, com o mesmo nome e o mesmo texto, no idioma **Português (Brasil)**, `pt_BR`. O teste `ModeloDeMensagemTest` garante que esta lista e o código são iguais.

## Alertas

- **Categoria:** utilidade.
- **Variáveis:** `{{1}}` é o título do alerta e `{{2}}`, quando existe, a mensagem.
- **Botão:** um, do tipo "acessar site", com o texto **Abrir no app** e o endereço dinâmico `https://<endereço do app>/{{1}}`.

| Nome | Texto |
|---|---|
| `gf_pendurado` | Gestão de Futebol. Cartões: {{1}}. {{2}} Para parar de receber, responda SAIR. |
| `gf_suspensao` | Gestão de Futebol. Cartões: {{1}}. {{2}} Para parar de receber, responda SAIR. |
| `gf_disponibilidade` | Gestão de Futebol. Disponibilidade do elenco: {{1}}. {{2}} Para parar de receber, responda SAIR. |
| `gf_retorno` | Gestão de Futebol. Disponibilidade do elenco: {{1}}. {{2}} Para parar de receber, responda SAIR. |
| `gf_fadiga` | Gestão de Futebol. Carga do elenco: {{1}}. O motivo está no app. Para parar de receber, responda SAIR. |
| `gf_falha_de_coleta` | Gestão de Futebol. Coleta de dados: {{1}}. Detalhes no app. Para parar de receber, responda SAIR. |
| `gf_fontes_em_conflito` | Gestão de Futebol. Dados: {{1}}. Confira no app. Para parar de receber, responda SAIR. |
| `gf_relatorio_pronto` | Gestão de Futebol. {{1}}. {{2}} Leia o relatório no app. Para parar de receber, responda SAIR. |
| `gf_relatorio_atualizado` | Gestão de Futebol. {{1}}. Veja no app o que mudou. Para parar de receber, responda SAIR. |
| `gf_relatorio_pendente` | Gestão de Futebol. Relatório automático: {{1}}. Detalhes no app. Para parar de receber, responda SAIR. |
| `gf_escalacao` | Gestão de Futebol. Próximo adversário: {{1}}. {{2}} Para parar de receber, responda SAIR. |

## Código de confirmação

- **Nome:** `gf_codigo`. **Categoria:** autenticação. **Botão:** copiar código.
- O texto é fixo do WhatsApp. Marque o aviso de segurança e a validade de 10 minutos (o mesmo valor de `gf.alertas.whatsapp.codigo.validade`).

## O que nunca entra nos textos

- Diagnóstico, tratamento ou qualquer dado clínico: o alerta de lesão traz só a disponibilidade e a previsão de retorno.
- O motivo da fadiga, o que mudou no relatório e o erro da coleta: ficam no app.

O aviso de que o limite de mensagens acabou não tem modelo: ele sai no painel e por e-mail.
