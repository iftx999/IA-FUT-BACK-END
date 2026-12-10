"""API do serviço de IA. Contrato em docs/api/ia-service.openapi.json (conferido nos testes)."""

import hmac
import logging
import re
import uuid
from typing import Annotated, Any, Literal

from fastapi import Depends, FastAPI, Header, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from ia_service import logs
from ia_service.config import Configuracao, configuracao
from ia_service.contratos import ModeloDaApi
from ia_service.execucao import Executor, RespostaRejeitada
from ia_service.llm.base import ProvedorIndisponivel, RespostaRecusada
from ia_service.llm.fabrica import criar_cliente
from ia_service.prompts import RepositorioDePrompts
from ia_service.tarefas import cenario, extracao, relatorio

log = logging.getLogger("ia_service.api")
_ID_VALIDO = re.compile(r"^[A-Za-z0-9._\-]{1,64}$")


class SaudeResposta(ModeloDaApi):
    status: Literal["ok"]
    provedor: str
    modelo: str
    prompts: dict[str, str]


class Problema(ModeloDaApi):
    type: str
    title: str
    status: int
    detail: str


def criar_app(cfg: Configuracao | None = None, executor: Executor | None = None) -> FastAPI:
    cfg = cfg or configuracao()
    logs.configurar()
    logs.registrar_segredo(cfg.token_servico.get_secret_value())
    prompts = RepositorioDePrompts(cfg.pasta_prompts)
    executor = executor or Executor(criar_cliente(cfg), prompts, cfg.novas_tentativas)

    app = FastAPI(
        title="Gestão de Futebol · Serviço de IA",
        version="1",
        description=(
            "Extração de fatos e redação de relatórios com saída validada. O LLM nunca escreve número "
            "que não esteja no dossiê. Autenticação: token de serviço no cabeçalho Authorization."
        ),
        docs_url=None,
        redoc_url=None,
    )
    bearer = HTTPBearer(auto_error=False)

    def autenticar(credenciais: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)]) -> None:
        esperado = cfg.token_servico.get_secret_value()
        recebido = credenciais.credentials if credenciais else ""
        if not esperado or not hmac.compare_digest(recebido.encode(), esperado.encode()):
            raise HTTPException(status_code=401, detail="token de serviço ausente ou inválido")

    def requisicao_id(x_correlation_id: Annotated[str | None, Header()] = None) -> str:
        if x_correlation_id and _ID_VALIDO.match(x_correlation_id):
            return x_correlation_id
        return uuid.uuid4().hex

    def problema(status: int, tipo: str, titulo: str, detalhe: str) -> JSONResponse:
        corpo = Problema(type=tipo, title=titulo, status=status, detail=detalhe)
        return JSONResponse(corpo.model_dump(), status_code=status, media_type="application/problem+json")

    @app.exception_handler(HTTPException)
    async def _http(_: Request, e: HTTPException) -> JSONResponse:
        return problema(e.status_code, "about:blank", "Erro", str(e.detail))

    @app.exception_handler(RequestValidationError)
    async def _entrada(_: Request, e: RequestValidationError) -> JSONResponse:
        campos = sorted({".".join(str(p) for p in erro["loc"][1:]) for erro in e.errors()})
        return problema(400, "about:blank", "Requisição inválida", "campos inválidos: " + ", ".join(campos))

    @app.exception_handler(RespostaRejeitada)
    async def _rejeitada(_: Request, e: RespostaRejeitada) -> JSONResponse:
        return problema(
            502,
            "/problemas/resposta-da-ia-rejeitada",
            "Resposta da IA rejeitada",
            f"A resposta do modelo falhou na validação em {e.tentativas} tentativa(s): "
            + "; ".join(e.motivos[:5]),
        )

    @app.exception_handler(RespostaRecusada)
    async def _recusada(_: Request, _e: RespostaRecusada) -> JSONResponse:
        return problema(502, "/problemas/ia-recusou", "A IA recusou o pedido", "O modelo recusou responder.")

    @app.exception_handler(ProvedorIndisponivel)
    async def _indisponivel(_: Request, e: ProvedorIndisponivel) -> JSONResponse:
        return problema(503, "/problemas/ia-indisponivel", "IA indisponível", str(e))

    erros = {
        400: {"model": Problema},
        401: {"model": Problema},
        502: {"model": Problema},
        503: {"model": Problema},
    }

    @app.get("/saude", operation_id="verificarSaude", response_model=SaudeResposta, tags=["saude"])
    def saude() -> SaudeResposta:
        return SaudeResposta(
            status="ok",
            provedor=executor.cliente.provedor,
            modelo=executor.cliente.modelo,
            prompts=prompts.versoes(),
        )

    @app.post(
        "/v1/fatos/extracoes",
        operation_id="extrairFatos",
        response_model=extracao.ExtracaoResposta,
        responses=erros,  # type: ignore[arg-type]
        dependencies=[Depends(autenticar)],
        tags=["fatos"],
    )
    def extrair(
        req: extracao.ExtracaoRequisicao, rid: Annotated[str, Depends(requisicao_id)]
    ) -> extracao.ExtracaoResposta:
        r = executor.executar(
            extracao.TAREFA,
            extracao.SaidaExtracao,
            extracao.variaveis(req),
            lambda s: extracao.validar(s, req),
            rid,
        )
        return extracao.ExtracaoResposta(
            fatos=[extracao.FatoExtraido(**f.model_dump()) for f in r.saida.fatos],
            modelo=r.modelo,
            versao_prompt=r.versao_prompt,
            tentativas=r.tentativas,
        )

    @app.post(
        "/v1/relatorios",
        operation_id="gerarRelatorio",
        response_model=relatorio.RelatorioResposta,
        responses=erros,  # type: ignore[arg-type]
        dependencies=[Depends(autenticar)],
        tags=["relatorios"],
    )
    def gerar(
        req: relatorio.RelatorioRequisicao, rid: Annotated[str, Depends(requisicao_id)]
    ) -> relatorio.RelatorioResposta:
        r = executor.executar(
            relatorio.TAREFA,
            relatorio.SaidaRelatorio,
            relatorio.variaveis(req),
            lambda s: relatorio.validar(s, req),
            rid,
        )
        return relatorio.RelatorioResposta.model_validate(
            {
                **r.saida.model_dump(),
                "modelo": r.modelo,
                "versao_prompt": r.versao_prompt,
                "tentativas": r.tentativas,
            }
        )

    @app.post(
        "/v1/cenarios/explicacoes",
        operation_id="explicarCenario",
        response_model=cenario.ExplicacaoResposta,
        responses=erros,  # type: ignore[arg-type]
        dependencies=[Depends(autenticar)],
        tags=["cenarios"],
    )
    def explicar(
        req: cenario.ExplicacaoRequisicao, rid: Annotated[str, Depends(requisicao_id)]
    ) -> cenario.ExplicacaoResposta:
        r = executor.executar(
            cenario.TAREFA,
            cenario.SaidaExplicacao,
            cenario.variaveis(req),
            lambda s: cenario.validar(s, req),
            rid,
        )
        return cenario.ExplicacaoResposta.model_validate(
            {
                **r.saida.model_dump(),
                "modelo": r.modelo,
                "versao_prompt": r.versao_prompt,
                "tentativas": r.tentativas,
            }
        )

    gerar_openapi = app.openapi

    def openapi_sem_422() -> dict[str, Any]:
        # Erro de entrada sai como 400 (Problem Details), não como o 422 padrão do FastAPI.
        if app.openapi_schema is None:
            esquema = gerar_openapi()
            for metodos in esquema["paths"].values():
                for op in metodos.values():
                    op["responses"].pop("422", None)
            for nome in ("HTTPValidationError", "ValidationError"):
                esquema["components"]["schemas"].pop(nome, None)
            app.openapi_schema = esquema
        return app.openapi_schema

    app.openapi = openapi_sem_422  # type: ignore[method-assign]
    return app
