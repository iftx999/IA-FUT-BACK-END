import json
import logging

from conftest import AUTH, TOKEN, cliente_http

from ia_service.llm.simulado import ClienteSimulado
from ia_service.logs import FormatoJson, mascarar

SEGREDO_CLINICO = "ruptura do ligamento cruzado anterior"
CHAVE = "sk-ant-api03-abcdefghijklmnop"


def test_log_da_chamada_tem_metadados_e_nao_tem_texto_nem_segredos(cfg, caplog):
    texto = f"O zagueiro Renan Sá teve {SEGREDO_CLINICO}. Chave vazada: {CHAVE}."
    resposta = {
        "fatos": [
            {
                "tipo": "LESAO",
                "atleta": "Renan Sá",
                "time": None,
                "descricao": SEGREDO_CLINICO,
                "valor": None,
                "trecho": "Renan Sá teve",
                "certeza": "AFIRMADO",
            }
        ]
    }
    with caplog.at_level(logging.INFO):
        r = cliente_http(cfg, ClienteSimulado([resposta])).post(
            "/v1/fatos/extracoes",
            json={"texto": texto, "fonte": {"nome": "J", "tipo": "IMPRENSA"}},
            headers={**AUTH, "X-Correlation-Id": "corr-123"},
        )
    assert r.status_code == 200
    linhas = [FormatoJson().format(rec) for rec in caplog.records]
    chamada = [json.loads(linha) for linha in linhas if '"llm.chamada"' in linha]
    assert len(chamada) == 1
    assert chamada[0]["requisicaoId"] == "corr-123"
    assert chamada[0]["modelo"] == "simulado"
    assert chamada[0]["versaoPrompt"] == "extrair-fatos@v2"
    assert isinstance(chamada[0]["duracaoMs"], int)
    tudo = "\n".join(linhas)
    for proibido in (SEGREDO_CLINICO, CHAVE, TOKEN, "Renan"):
        assert proibido not in tudo


def test_mascara_chaves_e_tokens_mesmo_que_alguem_registre_por_engano():
    assert mascarar(f"x {CHAVE} y") == "x [segredo] y"
    assert mascarar("Authorization: Bearer abc.def-123") == "Authorization: [segredo]"
    assert TOKEN not in mascarar(f"token={TOKEN}")


def test_id_de_requisicao_invalido_e_trocado(cfg, caplog):
    with caplog.at_level(logging.INFO):
        cliente_http(cfg, ClienteSimulado()).post(
            "/v1/fatos/extracoes",
            json={"texto": "x", "fonte": {"nome": "J", "tipo": "IMPRENSA"}},
            headers={**AUTH, "X-Correlation-Id": "a b {injecao};drop"},
        )
    linha = next(FormatoJson().format(r) for r in caplog.records if getattr(r, "dados", None))
    assert "injecao" not in linha
