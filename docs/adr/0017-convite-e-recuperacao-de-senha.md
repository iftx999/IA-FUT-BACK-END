# ADR 0017 · Convite, recuperação de senha e limite de tentativas

- **Data:** 2026-12-10
- **Status:** proposta (validades e limites a confirmar)

## Contexto

Usuário só nascia no seed de desenvolvimento, ninguém trocava a própria senha, e a ADR 0002 deixou pendentes a recuperação de senha, o limite de tentativas e a limpeza de tokens. O clube novo também precisa de um primeiro gestor sem que alguém escolha a senha dele (T037, T038).

## Opções consideradas

1. O gestor cria a conta com uma senha provisória: simples, mas o gestor conhece a senha de quem lê dado de saúde.
2. Link de uso único por e-mail, com a pessoa definindo a senha: depende de servidor de e-mail, já usado pelos alertas.
3. Serviço externo de identidade (SSO): resolve mais coisas, com custo e contrato a mais para clubes que ainda nem usam o sistema.

## Decisão

Opção 2, com o mesmo mecanismo para convite e recuperação.

- **Link:** 256 bits aleatórios; no banco só o hash SHA-256 (`token_de_senha`). Uso único, com validade (`CONVITE_VALIDADE` 72 h, `RECUPERACAO_VALIDADE` 1 h). Um link novo encerra o anterior. O valor vai depois do `#`, que o navegador não envia ao servidor: não aparece em log de acesso nem em `Referer`.
- **Convidado** não está ativo: não entra nem recebe alerta até definir a senha. O link nunca volta na resposta da API; só o comando de cadastro de clube o mostra, no terminal de quem opera.
- **Recuperação** responde igual exista ou não o e-mail, e o trabalho roda depois da resposta, para o tempo não denunciar.
- **Senha nova** encerra todas as sessões. Regra: tamanho mínimo (`SENHA_TAMANHO_MINIMO`, 10) e recusa do óbvio, sem exigir símbolo ou maiúscula. Senhas antigas valem até serem trocadas.
- **Limites por e-mail digitado** (guardado como hash): 10 senhas erradas em 15 min dão 429 com `Retry-After`, mesmo com a senha certa; 3 recuperações e 5 convites por hora. Recuperar a senha libera o login.
- **Gestor:** ninguém muda o próprio perfil nem encerra o próprio acesso, e toda mudança trava os gestores ativos e confere o autor entre eles. Assim dois gestores que se desativam ao mesmo tempo deixam um.
- **Trilha** `evento_de_usuario`, só inserção: quem convidou, mudou perfil, encerrou e devolveu o acesso, e as trocas de senha.
- **Clube novo** só pelo comando `criar-clube`. Não há endpoint.

## Consequências

- Sem servidor de e-mail (`SPRING_MAIL_HOST`) não há convite nem recuperação pela tela: a API responde 503 com a explicação.
- Quem souber o e-mail de alguém consegue travar o login dessa pessoa por até 15 min errando a senha. É o preço do limite por e-mail; a recuperação destrava.
- O limite por endereço de rede fica com o proxy reverso, que conhece o endereço real. Feito na T039 (ADR 0018).
- Mudança de perfil ou desativação vale na hora para a gestão de usuários e para renovar a sessão; nas outras telas, o token de acesso já emitido dura até `JWT_DURACAO_ACESSO` (15 min).
- O gestor pode dar o perfil MEDICO a alguém, o que abre dado de saúde. A tela avisa e a trilha registra.
- O e-mail é único em todo o sistema: a mesma pessoa não participa de dois clubes com o mesmo e-mail, e o convite recusado revela que o e-mail já tem cadastro.
- Fora desta decisão: segundo fator (feito na T041, ADR 0019), SSO e troca do e-mail de acesso.
