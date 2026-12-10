"""Gera o contrato OpenAPI do serviço: python -m ia_service.contrato > ../docs/api/ia-service.openapi.json"""

import json
import sys
from typing import Any

from pydantic import SecretStr

from ia_service.config import Configuracao
from ia_service.main import criar_app


def gerar() -> dict[str, Any]:
    app = criar_app(
        Configuracao(provedor="simulado", token_servico=SecretStr("token-so-para-gerar-o-contrato"))
    )
    return app.openapi()


def texto() -> str:
    return json.dumps(gerar(), ensure_ascii=False, indent=2, sort_keys=True) + "\n"


if __name__ == "__main__":
    sys.stdout.write(texto())
