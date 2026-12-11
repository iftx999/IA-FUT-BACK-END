# ADR 0019 · Verificação em duas etapas

- **Data:** 2026-12-11
- **Status:** proposta (falta decidir quais perfis são obrigados)

## Contexto

Uma senha descoberta abre o prontuário dos atletas. A ADR 0017 deixou o segundo fator fora (T041).

## Opções consideradas

1. Código por e-mail: nada a instalar, mas quem toma o e-mail já recupera a senha por ele.
2. Código por SMS ou WhatsApp: custo por mensagem, e o número pode ser clonado.
3. Código temporário de aplicativo autenticador (RFC 6238): sem custo nem serviço externo. Não impede uma página falsa de pedir o código na hora.
4. Passkey: a mais segura, porém depende do aparelho e exige mais telas de recuperação.

## Decisão

Opção 3, com códigos de recuperação. Passkey pode entrar depois, ao lado.

- **Login:** a senha certa sem código devolve 401 com `segundoFator = EXIGIDO`, sem sessão nem estado no servidor. A tela manda senha e código juntos. Senha errada responde como antes.
- **Código:** 6 números, 30 s, com um intervalo de folga para cada lado. O intervalo usado fica gravado, e o mesmo código não entra duas vezes.
- **Limite próprio:** 5 códigos errados em 15 min por e-mail. Trocar ou recuperar a senha não zera essa conta.
- **Segredo** cifrado (AES-GCM) com `SEGUNDO_FATOR_CHAVE`; códigos de recuperação só como HMAC. Sem a chave o recurso fica desligado, e quem já ativou não entra só com a senha.
- **Ativar** pede a senha e encerra as outras sessões. **Desativar** e gerar códigos pedem um código.
- **Exigência por perfil** em `SEGUNDO_FATOR_PERFIS` (ex.: `MEDICO,GESTOR`), vazia por padrão. Quem é obrigado e não ativou recebe um token sem perfil, que só alcança `/me` e `/me/segundo-fator`.
- **Celular perdido:** código de recuperação; outro gestor remove; para o gestor único, `remover-duas-etapas --email=` no servidor. Tudo na trilha e por e-mail.

## Consequências

- Perder a `SEGUNDO_FATOR_CHAVE` tranca quem ativou, até alguém remover a verificação. Ela fica no `.env` e precisa de cópia fora do servidor.
- Ligar a exigência vale na próxima renovação da sessão (até 15 min).
- O gestor consegue remover a verificação do médico, mas não entra no lugar dele: ainda falta a senha.
- Um aparelho antigo que tenta renovar uma sessão encerrada derruba todas as da pessoa, por suspeita de vazamento (regra da ADR 0002). Depois de ativar, pode ser preciso entrar de novo.
- A tela mostra o QR code, a chave para digitar e um atalho para o aplicativo. O QR code é desenhado no navegador com `qrcode-generator` (licença MIT, sem dependências): a chave não vai para serviço externo.
