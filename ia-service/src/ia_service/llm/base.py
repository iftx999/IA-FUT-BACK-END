"""Interface do cliente de LLM. O resto do serviço não conhece provedor nem SDK."""

from dataclasses import dataclass
from typing import Protocol

from pydantic import BaseModel


@dataclass(frozen=True)
class PedidoLLM:
    """Instruções (sistema) e dados (usuario) já renderizados a partir de um prompt versionado."""

    tarefa: str
    versao_prompt: str
    sistema: str
    usuario: str


@dataclass(frozen=True)
class SaidaLLM:
    """O texto cru que o modelo devolveu (deve ser JSON) e os metadados para o log."""

    texto: str
    modelo: str
    tokens_entrada: int = 0
    tokens_saida: int = 0


class RespostaRecusada(Exception):
    """O modelo recusou responder (stop_reason "refusal"). Não adianta repetir o mesmo pedido."""


class ProvedorIndisponivel(Exception):
    """Falha de rede, limite ou erro do provedor depois das novas tentativas do próprio SDK."""


class ClienteLLM(Protocol):
    @property
    def provedor(self) -> str: ...

    @property
    def modelo(self) -> str: ...

    def gerar(self, pedido: PedidoLLM, formato: type[BaseModel]) -> SaidaLLM:
        """Pede ao modelo uma resposta no formato (esquema JSON do modelo Pydantic) e devolve o texto cru.

        Quem chama valida o texto; o cliente não decide se a resposta serve.
        """
        ...
