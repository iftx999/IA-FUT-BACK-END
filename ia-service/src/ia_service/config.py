"""Configuração por variável de ambiente. Nada de segredo no repositório."""

from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

RAIZ = Path(__file__).resolve().parents[2]


class Configuracao(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="IA_", extra="ignore")

    # Token que o back-end manda em "Authorization: Bearer ...". Sem ele, só /saude responde.
    token_servico: SecretStr = SecretStr("")

    # Provedor e modelo: trocar é só configuração (ADR 0013). "simulado" não chama rede nenhuma.
    provedor: Literal["anthropic", "simulado"] = "simulado"
    modelo: str = "claude-opus-5-5"
    esforco: Literal["low", "medium", "high", "xhigh", "max"] = "high"
    max_tokens: int = Field(default=16000, ge=256)
    timeout_s: float = Field(default=120.0, gt=0)
    # Quando o modelo recusa, a API refaz no modelo de reserva (parâmetro "fallbacks" da Anthropic).
    reserva_em_recusa: bool = True

    # Resposta fora do formato é rejeitada e pedida de novo no máximo este número de vezes.
    novas_tentativas: int = Field(default=1, ge=0, le=5)

    pasta_prompts: Path = RAIZ / "prompts"
    pasta_golden: Path = RAIZ / "golden"

    @field_validator("token_servico")
    @classmethod
    def _token_forte(cls, valor: SecretStr) -> SecretStr:
        if valor.get_secret_value() and len(valor.get_secret_value()) < 16:
            raise ValueError("IA_TOKEN_SERVICO precisa de pelo menos 16 caracteres")
        return valor


@lru_cache
def configuracao() -> Configuracao:
    return Configuracao()
