"""Logs estruturados (uma linha JSON por evento).

Regra: nunca registrar o texto enviado ao LLM nem a resposta dele (podem citar atletas), e nunca segredos.
Só metadados: requisição, tarefa, modelo, versão do prompt, tentativa, tempo e tokens. Um filtro ainda
mascara qualquer coisa com cara de chave, por garantia.
"""

import json
import logging
import re
import sys
from typing import Any

_CHAVE = re.compile(r"(sk-ant-[A-Za-z0-9_\-]+|Bearer\s+[A-Za-z0-9._\-]+)")
_segredos: set[str] = set()


def registrar_segredo(valor: str) -> None:
    """Valores (token de serviço, chave) que nunca podem aparecer em log."""
    if len(valor) >= 8:  # valor curto mascararia pedaços de palavras comuns
        _segredos.add(valor)


def mascarar(texto: str) -> str:
    texto = _CHAVE.sub("[segredo]", texto)
    for s in _segredos:
        texto = texto.replace(s, "[segredo]")
    return texto


class FormatoJson(logging.Formatter):
    def format(self, record: logging.LogRecord) -> str:
        dados: dict[str, Any] = {
            "nivel": record.levelname,
            "logger": record.name,
            "mensagem": record.getMessage(),
        }
        extra = getattr(record, "dados", None)
        if isinstance(extra, dict):
            dados.update(extra)
        if record.exc_info and record.exc_info[0] is not None:
            # Só o tipo da exceção: a mensagem pode carregar trecho da entrada.
            dados["erro"] = record.exc_info[0].__name__
        return mascarar(json.dumps(dados, ensure_ascii=False, default=str))


def configurar() -> None:
    raiz = logging.getLogger()
    if any(isinstance(h.formatter, FormatoJson) for h in raiz.handlers):
        return
    saida = logging.StreamHandler(sys.stdout)
    saida.setFormatter(FormatoJson())
    raiz.handlers = [saida]
    raiz.setLevel(logging.INFO)
    # O SDK e o httpx registram URLs e cabeçalhos em DEBUG; fica em WARNING.
    for nome in ("anthropic", "httpx", "httpx2", "httpcore"):
        logging.getLogger(nome).setLevel(logging.WARNING)


def evento(logger: logging.Logger, mensagem: str, **dados: Any) -> None:
    logger.info(mensagem, extra={"dados": dados})
