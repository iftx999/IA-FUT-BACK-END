# T021 · Serviço de IA base

- **Fase:** 3
- **Depende de:** T012
- **Status:** concluída (falta o CI verde, a rodada do golden set com o LLM real e a decisão do modelo na ADR 0013)

## Contexto

O serviço de IA é separado do backend, em Python com FastAPI. O LLM nunca escreve um número que não esteja no banco com fonte. Ver `docs/04-ia-adversario.md`.

## Objetivo

Esqueleto do serviço de IA com contrato claro com o backend, saída estruturada validada e testes de qualidade.

## Escopo

- Projeto em `ia-service/` com FastAPI, Pydantic, Docker, testes e lint, e entrada no `docker-compose.yml` e no CI.
- Contrato com o backend (OpenAPI do serviço): endpoints para extrair fatos, gerar relatório e verificar saúde. Autenticação entre serviços (token de serviço).
- Cliente de LLM atrás de uma interface, para trocar de provedor ou modelo sem mexer no resto. O **modelo é decisão em aberto** (custo e qualidade em português): registrar em ADR após comparar em um conjunto de casos.
- Toda resposta do LLM é pedida em formato estruturado e **validada com Pydantic**. Resposta fora do formato é rejeitada e reprocessada no máximo um número configurável de vezes.
- Prompts versionados no repositório (arquivos, não strings soltas no código).
- Conjunto fixo de casos de teste ("golden set") rodado a cada mudança de prompt ou modelo, com resultado comparável.
- Logs sem dado médico e sem segredos. Registrar identificador da requisição, modelo, versão do prompt e tempo.
- Chaves em variáveis de ambiente.

## Fora de escopo

- Extração, verificação e relatório em si (T022 a T025).

## Critérios de aceite

- [x] O backend chama o serviço e recebe resposta validada.
- [x] Resposta malformada do LLM é rejeitada e não chega ao backend.
- [x] Trocar o modelo é uma mudança de configuração.
- [x] O golden set roda no CI (com o LLM simulado) e localmente (com o LLM real). A rodada real ainda não foi feita: custa e depende da credencial.
- [x] Nenhum log contém dado clínico nem chave de API.

## Testes

- Unitários da validação com Pydantic e da política de nova tentativa.
- Contrato: backend e serviço de IA concordam com o OpenAPI.

## Definição de pronto

Critérios marcados e ADR do modelo de LLM registrado.

## Notas de implementação

- **Serviço** (`ia-service/`):
  - Endpoints: `GET /saude`, `POST /v1/fatos/extracoes` e `POST /v1/relatorios`.
  - Erros seguem Problem Details:
    - `400`: entrada inválida.
    - `401`: token ausente ou errado.
    - `502`: resposta rejeitada ou recusa do modelo.
    - `503`: provedor indisponível.
  - Contrato em `docs/api/ia-service.openapi.json`.
- **Validação:** `Executor` (formato e regras da tarefa) com `IA_NOVAS_TENTATIVAS`. A extração e o relatório são esqueletos: os tipos de fato e as seções finais são da T022 e da T025.
- **Cliente de LLM:**
  - `ClienteLLM`, com duas implementações:
    - `ClienteAnthropic`: saída estruturada, esforço configurável e modelo de reserva em recusa.
    - `ClienteSimulado`: respostas gravadas.
  - O SDK repete sozinho os erros transitórios. O `Executor` repete só as respostas inválidas.
- **Back-end:** porta `ServicoDeIa`, implementada pelo `ClienteDoServicoDeIa` (HTTP/1.1, token, `X-Correlation-Id`, campo desconhecido é erro).
- **Testes do back-end:**
  - `ClienteDoServicoDeIaTest`: servidor falso.
  - `ContratoDoServicoDeIaTest`: os records batem com o contrato.
  - `ServicoDeIaIT`: constrói a imagem do serviço e chama de verdade.
- **Testes do serviço:**
  - 38 testes: validação, nova tentativa, API, logs sem texto e sem segredo, request da Anthropic com transporte falso, contrato e prompts.
  - O golden set tem 9 casos: 6 de extração e 3 de relatório.
- **CI:** novo job `ia-service`, com ruff, mypy, pytest, pip-audit e a imagem Docker. No `docker-compose`, o serviço `ia-service` usa o LLM simulado por padrão.
- **Fora daqui:** ligar a extração à ingestão (T022) e o relatório ao dossiê (T025).
