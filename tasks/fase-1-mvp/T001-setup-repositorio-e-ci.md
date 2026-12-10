# T001 · Setup do repositório, ambiente local e CI

- **Fase:** 1
- **Depende de:** nenhuma
- **Status:** em andamento

## Contexto

Base técnica sobre a qual todas as outras tarefas rodam. Segue `docs/01-arquitetura.md` e as regras do `CLAUDE.md`.

## Objetivo

Ter back-end, front-end e banco rodando localmente com um comando, com build, testes e lint em CI.

## Escopo

- Pastas `backend/` e `frontend/` (e `ia-service/` vazia, só com README).
- Back-end: Spring Boot 3 com Java 21, pacotes organizados em hexagonal (domínio, aplicação, adaptadores), Flyway com migração baseline, Actuator de saúde, OpenAPI exposto em `/api/v1/docs`, Problem Details para erros.
- Front-end: Angular com `strict` ligado, ESLint e Prettier, rota inicial e layout base simples (o template visual definitivo ainda está em decisão, então não instale template pago).
- `docker-compose.yml` com PostgreSQL.
- CI (GitHub Actions) em todo PR: build, testes, lint e varredura de dependências do back e do front.
- Atualizar a seção "Comandos" do `CLAUDE.md` com os comandos reais.

## Fora de escopo

- Autenticação (T002), qualquer entidade de negócio, Kafka, Redis, serviço de IA.

## Critérios de aceite

- [x] `docker compose up` sobe o PostgreSQL.
- [x] Build e testes do back-end passam com um comando documentado.
- [x] Build, lint e testes do front-end passam com um comando documentado.
- [x] Endpoint de saúde responde 200 e o OpenAPI abre.
- [ ] CI roda e fica verde em um PR de exemplo.
- [x] Seção "Comandos" do `CLAUDE.md` preenchida.

## Testes

- Um teste de integração com Testcontainers que sobe o contexto com PostgreSQL e aplica as migrações.

## Definição de pronto

Critérios de aceite marcados, CI verde e README da raiz com instruções de execução.
