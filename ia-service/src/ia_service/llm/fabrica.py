from ia_service.config import Configuracao
from ia_service.llm.base import ClienteLLM
from ia_service.llm.simulado import ClienteSimulado


def criar_cliente(cfg: Configuracao) -> ClienteLLM:
    if cfg.provedor == "anthropic":
        from ia_service.llm.anthropic_cliente import ClienteAnthropic

        return ClienteAnthropic(cfg)
    return ClienteSimulado(modelo="simulado")
