import pytest
from fastapi.testclient import TestClient
from pydantic import SecretStr

from ia_service.config import RAIZ, Configuracao
from ia_service.execucao import Executor
from ia_service.llm.simulado import ClienteSimulado
from ia_service.main import criar_app
from ia_service.prompts import RepositorioDePrompts

TOKEN = "token-de-servico-de-teste-123"


@pytest.fixture
def cfg() -> Configuracao:
    return Configuracao(provedor="simulado", token_servico=SecretStr(TOKEN), novas_tentativas=1)


@pytest.fixture
def prompts() -> RepositorioDePrompts:
    return RepositorioDePrompts(RAIZ / "prompts")


def cliente_http(cfg: Configuracao, simulado: ClienteSimulado) -> TestClient:
    executor = Executor(simulado, RepositorioDePrompts(cfg.pasta_prompts), cfg.novas_tentativas)
    return TestClient(criar_app(cfg, executor))


AUTH = {"Authorization": f"Bearer {TOKEN}"}
