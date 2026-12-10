# T002 · Autenticação e perfis de acesso

- **Fase:** 1
- **Depende de:** T001
- **Status:** em andamento

## Contexto

Cinco perfis com visões diferentes (ver `docs/00-visao.md`). A autorização real é sempre do back-end.

## Objetivo

Login seguro e controle de acesso por perfil no back e no front.

## Escopo

- Entidade Usuário (nome, e-mail, senha com hash forte, perfil).
- Perfis: GESTOR, COMISSAO_TECNICA, PREPARACAO_FISICA, MEDICO, ANALISTA.
- Login com JWT de curta duração e renovação. Senha nunca em log.
- Spring Security com autorização por perfil nos endpoints (anotações ou configuração central).
- Endpoint `GET /api/v1/me` com dados do usuário logado e seu perfil.
- Front: tela de login, interceptor que anexa o token e trata 401 e 403, guards de rota por perfil, redirecionamento por perfil.
- Seed de um usuário GESTOR para desenvolvimento, só em ambiente local.

## Fora de escopo

- Cadastro de clube e isolamento por clube (T003), recuperação de senha, login social.

## Critérios de aceite

- [x] Login válido devolve token. Credencial errada devolve 401 sem revelar qual campo falhou.
- [x] Endpoint restrito por perfil devolve 403 para perfil sem permissão.
- [x] Token expirado é rejeitado e o front volta para o login.
- [x] Guards do front escondem rotas fora do perfil, mas o back-end continua validando.
- [x] Senhas armazenadas apenas como hash.

## Testes

- Unitários de domínio e de serviço de autenticação.
- Integração (Testcontainers): matriz de perfil por endpoint com 200, 401 e 403.
- Front: teste do guard e do interceptor.

## Notas de implementação

- Estratégia de sessão e tokens em `docs/adr/0002-sessao-e-tokens.md`.
- Endpoints: `POST /api/v1/auth/login`, `POST /api/v1/auth/renovar`, `POST /api/v1/auth/sair`, `GET /api/v1/me` e `GET /api/v1/usuarios` (GESTOR, paginado), usado para provar a restrição por perfil.
- Matriz de perfis em `backend/.../MatrizDePerfisIT.java`.
- Pendente: "testes passando no CI" depende do repositório no GitHub (mesma situação da T001).

## Definição de pronto

Critérios marcados, OpenAPI atualizado, testes passando no CI.
