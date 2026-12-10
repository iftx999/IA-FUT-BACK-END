# ADR 0002 · Sessão com JWT curto e renovação por cookie HttpOnly

- **Data:** 2026-12-07
- **Status:** aceita

## Contexto

A T002 pede login com JWT de curta duração e renovação, senha nunca em log e o front voltando ao login quando o token expira. O front é uma SPA Angular servida na mesma origem da API (em dev, pelo proxy do `ng serve`). Dados de saúde circulam no sistema, então vazar uma sessão é grave.

## Opções consideradas

1. Access e refresh token no `localStorage`: simples, mas qualquer XSS lê os dois e mantém a sessão indefinidamente.
2. Sessão de servidor com cookie: robusta, mas foge do JWT pedido na arquitetura e exige proteção CSRF em toda a API.
3. Access token curto só em memória e refresh token opaco em cookie HttpOnly, `SameSite=Strict`, restrito a `/api/v1/auth`.

## Decisão

Opção 3.

- Access token: JWT HS256 com `sub` (id do usuário), `perfil`, `iss`, `iat`, `exp` e `jti`. Duração configurável (`JWT_DURACAO_ACESSO`, padrão 15 min). Segredo em `JWT_SEGREDO`, obrigatório fora do perfil `local`.
- Refresh token: 256 bits aleatórios. No banco fica só o hash SHA-256 (`token_renovacao`). É de uso único (rotação a cada renovação). Duração configurável (`JWT_DURACAO_RENOVACAO`, padrão 7 dias).
- Reuso de um refresh token já revogado é tratado como vazamento: todas as sessões do usuário são revogadas.
- Senhas com `DelegatingPasswordEncoder` (bcrypt, prefixo `{bcrypt}`), o que permite migrar de algoritmo sem reset. Limite de 72 bytes por causa do bcrypt.
- Login com credencial errada, e-mail inexistente ou usuário inativo devolve sempre o mesmo 401. Para e-mail inexistente, o servidor roda um hash fictício, para o tempo de resposta não denunciar quais e-mails existem.
- CSRF desligado: a API só aceita `Authorization: Bearer`, e o único cookie (`SameSite=Strict`, path `/api/v1/auth`) só serve para renovar ou sair.

## Consequências

- Recarregar a página chama `/auth/renovar` antes da primeira navegação, para retomar a sessão.
- Desativar um usuário bloqueia novas renovações na hora. Tokens de acesso já emitidos valem até expirar (no máximo a duração do access token).
- Em produção o cookie exige HTTPS (`COOKIE_SEGURO=true`, o padrão).
- Pendências fora do escopo da T002: limite de tentativas de login (força bruta), recuperação de senha e limpeza periódica dos tokens expirados.
