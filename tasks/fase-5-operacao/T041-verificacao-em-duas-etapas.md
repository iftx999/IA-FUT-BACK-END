# T041 · Verificação em duas etapas

- **Fase:** 5
- **Depende de:** T037, T039
- **Status:** concluída

## Contexto

Hoje basta a senha para abrir o prontuário de um atleta. A ADR 0017 deixou em aberto o segundo fator, principalmente para o perfil médico.

## Objetivo

Quem descobrir a senha de alguém não consegue entrar sem o celular da pessoa.

## Escopo

- **Ativar em Minha conta:** confirma a senha, lê o QR code (ou digita a chave) num aplicativo autenticador e digita o código. Recebe códigos de recuperação de uso único.
- **Login:** depois da senha certa, pede o código de 6 números ou um código de recuperação. Código não vale duas vezes e tem limite de tentativas próprio.
- **Exigência por perfil, configurável:** quem for obrigado e ainda não ativou só consegue ativar. Padrão: ninguém é obrigado, até a decisão do responsável.
- **Celular perdido:** código de recuperação, ou outro gestor remove a verificação. Para o gestor único, um comando no servidor.
- **Trilha e e-mail** em cada mudança. Segredo cifrado no banco.

## Fora de escopo

- Código por SMS, WhatsApp ou e-mail, chave física ou passkey, "confiar neste aparelho", exigência por clube na tela.

## Critérios de aceite

- [x] Com a verificação ativa, senha certa sem código não abre sessão.
- [x] O mesmo código não serve duas vezes, e o de recuperação vale uma vez só.
- [x] Códigos errados em excesso são recusados por um tempo, e trocar a senha não zera essa conta.
- [x] Perfil obrigado que não ativou não lê nenhum dado do clube até ativar.
- [x] Ativar e desativar exigem prova (senha ou código), avisam por e-mail e ficam na trilha.
- [x] Outro gestor do clube remove a verificação; o de outro clube, não.
- [x] Segredo e códigos não aparecem em banco aberto, log nem trilha.

## Testes

- Unitários: código temporário com os vetores da RFC 6238, códigos de recuperação e login.
- Integração: todos os critérios acima.
- Ponta a ponta: ativar, entrar com o código e com um de recuperação, e o gestor remover.

## Definição de pronto

Critérios marcados, contrato OpenAPI atualizado, telas verificadas em celular e computador, ADR registrada.
