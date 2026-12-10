"""LLM simulado: devolve respostas gravadas, sem rede. Usado no CI, nos testes e no docker-compose local."""

import json
from collections.abc import Callable, Sequence

from pydantic import BaseModel

from ia_service.llm.base import PedidoLLM, RespostaRecusada, SaidaLLM

RECUSA = "__recusa__"


class ClienteSimulado:
    """Cada chamada consome a próxima resposta da fila. Fila vazia: a resposta simulada do formato
    (``simulada(pedido)``), se houver, ou a vazia.

    Uma resposta pode ser texto (devolvido como veio, mesmo malformado), um dict (vira JSON) ou o marcador
    RECUSA, que simula o modelo recusando.
    """

    def __init__(
        self,
        respostas: Sequence[str | dict[str, object]] = (),
        modelo: str = "simulado",
        ao_chamar: Callable[[PedidoLLM], None] | None = None,
    ) -> None:
        self._fila = list(respostas)
        self._modelo = modelo
        self._ao_chamar = ao_chamar
        self.pedidos: list[PedidoLLM] = []

    @property
    def provedor(self) -> str:
        return "simulado"

    @property
    def modelo(self) -> str:
        return self._modelo

    def gerar(self, pedido: PedidoLLM, formato: type[BaseModel]) -> SaidaLLM:
        self.pedidos.append(pedido)
        if self._ao_chamar:
            self._ao_chamar(pedido)
        if not self._fila:
            simulada = getattr(formato, "simulada", None)
            if callable(simulada):
                return SaidaLLM(texto=simulada(pedido).model_dump_json(by_alias=True), modelo=self._modelo)
            vazio = getattr(formato, "vazio", None)
            texto = vazio().model_dump_json(by_alias=True) if callable(vazio) else "{}"
            return SaidaLLM(texto=texto, modelo=self._modelo)
        resposta = self._fila.pop(0)
        if resposta == RECUSA:
            raise RespostaRecusada("simulada")
        texto = resposta if isinstance(resposta, str) else json.dumps(resposta, ensure_ascii=False)
        return SaidaLLM(texto=texto, modelo=self._modelo)
