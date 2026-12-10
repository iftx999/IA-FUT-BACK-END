import os

from ia_service.config import RAIZ
from ia_service.contrato import texto

ARQUIVO = RAIZ.parent / "docs" / "api" / "ia-service.openapi.json"


def test_contrato_versionado_bate_com_o_servico():
    atual = texto()
    if os.environ.get("IA_ATUALIZAR_CONTRATO") == "1":
        ARQUIVO.write_text(atual, encoding="utf-8")
    assert ARQUIVO.exists(), "rode com IA_ATUALIZAR_CONTRATO=1 para gerar o contrato"
    assert ARQUIVO.read_text(encoding="utf-8") == atual, (
        "contrato desatualizado: rode IA_ATUALIZAR_CONTRATO=1 pytest tests/test_contrato.py"
    )


def test_todo_endpoint_tem_operation_id_e_os_de_negocio_exigem_token():
    import json

    contrato = json.loads(texto())
    for caminho, metodos in contrato["paths"].items():
        for metodo, op in metodos.items():
            assert op.get("operationId"), f"{metodo} {caminho} sem operationId"
            if caminho.startswith("/v1/"):
                assert op.get("security"), f"{metodo} {caminho} sem segurança"
