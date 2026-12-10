# T037 · Gestão de usuários e senhas

- **Fase:** 5
- **Depende de:** T002, T003, T010
- **Status:** concluída (falta o CI verde)

## Contexto

A T002 entregou login e perfis, mas usuário só nasce no seed de desenvolvimento e ninguém troca a própria senha. A ADR 0002 deixou pendentes o limite de tentativas de login e a recuperação de senha.

## Objetivo

O gestor cuida de quem acessa o clube, e cada pessoa cuida da própria senha, sem ninguém mexer no banco.

## Escopo

- **Convite:** o gestor informa nome, e-mail e perfil. A pessoa recebe um link de uso único e define a própria senha. Reenviar invalida o link anterior.
- **Gestão:** mudar nome e perfil, desativar e reativar. O gestor não muda o próprio perfil nem se desativa, e o clube nunca fica sem gestor ativo.
- **Senha:** trocar a própria (com a atual) e recuperar por e-mail. A resposta da recuperação não revela se o e-mail existe.
- **Proteção:** limite de tentativas de login e de pedidos de recuperação, política de senha configurável, link guardado só como hash.
- **Trilha:** quem convidou, mudou perfil, desativou, reativou, e quando a senha foi definida ou trocada.
- Mudar perfil, desativar ou trocar a senha encerra as sessões abertas da pessoa.

## Fora de escopo

- Login único (SSO), segundo fator, um usuário em vários clubes, troca do e-mail de acesso.

## Critérios de aceite

- [x] O gestor convida, a pessoa define a senha pelo link e entra com o perfil certo.
- [x] Link vencido, usado ou de convite substituído não funciona.
- [x] Usuário desativado não entra nem renova a sessão, e pode ser reativado.
- [x] O clube nunca fica sem gestor ativo.
- [x] "Esqueci a senha" responde igual para e-mail existente e inexistente.
- [x] Tentativas de login em excesso são recusadas por um tempo.
- [x] Nenhum token ou senha aparece em log, resposta ou trilha.
- [x] Gestor de um clube não vê nem altera usuário de outro.

## Testes

- Unitários: política de senha, limite de tentativas, situação do usuário.
- Integração: todos os critérios acima, com servidor de e-mail de teste.
- Ponta a ponta: convidar, definir a senha, entrar, trocar e recuperar.

## Definição de pronto

Critérios marcados, telas verificadas em celular e computador, ADR registrada.

## Notas da execução

- Decisões na ADR 0017; guia em `docs/13-usuarios-e-clubes.md`.
- Premissas configuráveis a confirmar: convite 72 h, recuperação 1 h, senha de 10 caracteres ou mais, 10 senhas erradas em 15 min, 3 recuperações e 5 convites por hora.
- A porta `CanalEmail` saiu de `alertas` para `compartilhado`, porque `identidade` também manda e-mail.
- O limite por endereço de rede fica para o proxy reverso, na implantação.
- Prints: `prints/T037-usuarios/`. Entrega em servidor de e-mail real não foi testada, só no Mailpit.
