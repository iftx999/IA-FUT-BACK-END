"""Cliente da API da Anthropic (Claude). Saída estruturada pelo esquema do modelo Pydantic.

Usa create (não parse): a leitura e a validação do JSON são do Executor, e assim a recusa e o corte por
max_tokens são vistos antes de qualquer tentativa de ler o texto.

A chave vem do ambiente (ANTHROPIC_API_KEY ou o login do `ant auth login`), nunca da configuração do
serviço. Erros transitórios (429, 5xx, rede) o SDK já repete sozinho (max_retries).
"""

from typing import Any

import anthropic
from pydantic import BaseModel

from ia_service.config import Configuracao
from ia_service.llm.base import PedidoLLM, ProvedorIndisponivel, RespostaRecusada, SaidaLLM

BETA_RESERVA = "server-side-fallback-2026-07-01"


class ClienteAnthropic:
    def __init__(self, cfg: Configuracao, cliente: anthropic.Anthropic | None = None) -> None:
        self._cfg = cfg
        self._cliente = cliente or anthropic.Anthropic(timeout=cfg.timeout_s, max_retries=2)

    @property
    def provedor(self) -> str:
        return "anthropic"

    @property
    def modelo(self) -> str:
        return self._cfg.modelo

    def gerar(self, pedido: PedidoLLM, formato: type[BaseModel]) -> SaidaLLM:
        argumentos: dict[str, Any] = {
            "model": self._cfg.modelo,
            "max_tokens": self._cfg.max_tokens,
            "system": pedido.sistema,
            "messages": [{"role": "user", "content": pedido.usuario}],
            "output_config": {
                "effort": self._cfg.esforco,
                "format": {"type": "json_schema", "schema": anthropic.transform_schema(formato)},
            },
        }
        try:
            if self._cfg.reserva_em_recusa:
                resposta = self._cliente.beta.messages.create(
                    **argumentos, betas=[BETA_RESERVA], fallbacks="default"
                )
            else:
                resposta = self._cliente.beta.messages.create(**argumentos)
        except anthropic.BadRequestError as e:
            raise ProvedorIndisponivel(f"pedido recusado pela API ({e.status_code})") from None
        except (anthropic.APIStatusError, anthropic.APIConnectionError) as e:
            raise ProvedorIndisponivel(type(e).__name__) from None

        if resposta.stop_reason == "refusal":
            raise RespostaRecusada(getattr(resposta.stop_details, "category", None) or "sem categoria")
        texto = "".join(b.text for b in resposta.content if b.type == "text")
        if resposta.stop_reason == "max_tokens":
            texto = ""  # cortada no meio: não é JSON confiável
        return SaidaLLM(
            texto=texto,
            modelo=resposta.model,
            tokens_entrada=resposta.usage.input_tokens,
            tokens_saida=resposta.usage.output_tokens,
        )
