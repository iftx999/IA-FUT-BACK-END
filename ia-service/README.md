# ia-service

Serviço de IA em Python com FastAPI (T021, ADR 0013). Extrai fatos de textos e redige o relatório do adversário. O LLM só interpreta e redige: toda resposta é validada antes de voltar ao back-end. Ver `docs/04-ia-adversario.md`.

## Como funciona

- **Contrato:** fica em `docs/api/ia-service.openapi.json`. Os endpoints são:
  - `GET /saude`, aberto.
  - `POST /v1/fatos/extracoes`, com token de serviço.
  - `POST /v1/relatorios`, com token de serviço.
  - `POST /v1/cenarios/explicacoes`, com token de serviço (T033).

  O token vai em `Authorization: Bearer <IA_TOKEN_SERVICO>`. O identificador de correlação vai em `X-Correlation-Id`.
- **Provedor e modelo:** o cliente de LLM fica atrás da interface `ClienteLLM` (`src/ia_service/llm`). Trocar de modelo ou provedor é configuração (`IA_PROVEDOR`, `IA_MODELO`, `IA_ESFORCO`). O provedor `simulado` não usa rede e é o padrão local e do CI.
- **Validação:**
  - A resposta é pedida em JSON pelo esquema do modelo Pydantic e validada em duas camadas:
    1. O formato.
    2. As regras da tarefa: o trecho citado está no texto, a citação existe no dossiê e o número escrito aparece no fato citado.
  - Resposta fora do formato volta ao modelo com os motivos, no máximo `IA_NOVAS_TENTATIVAS` vezes. Esgotadas as tentativas, a resposta é `502` e nada chega ao back-end.
- **Prompts:** ficam em `prompts/<tarefa>/v<N>.md` e vale a maior versão. A versão vai para a resposta e para o log.
- **Logs:** uma linha JSON por chamada, com requisição, tarefa, modelo, versão do prompt, tentativa, tempo e tokens. Nunca entram o texto, a resposta do modelo ou segredos.

## Comandos (a partir de `ia-service/`)

| O quê | Comando |
|---|---|
| Ambiente | `python3 -m venv .venv && .venv/bin/pip install --require-hashes -r requirements-dev.txt && .venv/bin/pip install --no-deps --no-build-isolation -e .` |
| Testes, lint e tipos | `.venv/bin/pytest && .venv/bin/ruff check src tests && .venv/bin/ruff format --check src tests && .venv/bin/mypy` |
| Atualizar o contrato | `IA_ATUALIZAR_CONTRATO=1 .venv/bin/pytest tests/test_contrato.py` |
| Rodar local (porta 8090) | `IA_TOKEN_SERVICO=token-local .venv/bin/uvicorn ia_service.main:criar_app --factory --port 8090` |
| Golden set com o LLM simulado | `.venv/bin/python -m ia_service.golden` |
| Golden set com o Claude (custa) | `IA_PROVEDOR=anthropic IA_MODELO=claude-opus-5-5 .venv/bin/python -m ia_service.golden` |

O golden set com o LLM real usa a credencial da Anthropic do ambiente: `ant auth login` ou `ANTHROPIC_API_KEY`. O resultado de cada execução fica em `golden/resultados/`, fora do git, com o modelo e as versões dos prompts, para comparar execuções.

## Configuração

| Variável | Padrão | O quê |
|---|---|---|
| `IA_TOKEN_SERVICO` | vazio (recusa tudo) | Token que o back-end envia |
| `IA_PROVEDOR` | `simulado` | `anthropic` ou `simulado` |
| `IA_MODELO` | `claude-opus-5-5` | Modelo do provedor (ADR 0013, em aberto) |
| `IA_ESFORCO` | `high` | Esforço do modelo (`low` a `max`) |
| `IA_MAX_TOKENS` | `16000` | Limite de saída por chamada |
| `IA_TIMEOUT_S` | `120` | Tempo máximo por chamada |
| `IA_RESERVA_EM_RECUSA` | `true` | Se o modelo recusar, a API tenta o modelo de reserva (`fallbacks`) |
| `IA_NOVAS_TENTATIVAS` | `1` | Quantas vezes pedir de novo uma resposta inválida |
| `ANTHROPIC_API_KEY` | – | Chave da Anthropic (ou o login do `ant auth login`) |
