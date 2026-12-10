from conftest import AUTH, TOKEN, cliente_http

from ia_service.llm.simulado import RECUSA, ClienteSimulado

TEXTO = "O zagueiro Renan Sá está suspenso para o jogo de domingo."
CORPO = {"texto": TEXTO, "fonte": {"nome": "Jornal", "tipo": "IMPRENSA"}, "timeAlvo": "Real Planalto"}
BOA = {
    "fatos": [
        {
            "tipo": "SUSPENSAO",
            "atleta": "Renan Sá",
            "time": "Real Planalto",
            "descricao": "Suspenso.",
            "valor": None,
            "trecho": "Renan Sá está suspenso",
            "certeza": "AFIRMADO",
        }
    ]
}


def test_saude_e_aberta_e_mostra_modelo_e_prompts(cfg):
    r = cliente_http(cfg, ClienteSimulado()).get("/saude")
    assert r.status_code == 200
    assert r.json() == {
        "status": "ok",
        "provedor": "simulado",
        "modelo": "simulado",
        "prompts": {
            "explicar-cenario": "explicar-cenario@v1",
            "extrair-fatos": "extrair-fatos@v2",
            "gerar-relatorio": "gerar-relatorio@v4",
        },
    }


def test_sem_token_ou_com_token_errado_e_401(cfg):
    http = cliente_http(cfg, ClienteSimulado([BOA]))
    assert http.post("/v1/fatos/extracoes", json=CORPO).status_code == 401
    r = http.post("/v1/fatos/extracoes", json=CORPO, headers={"Authorization": "Bearer outro"})
    assert r.status_code == 401
    assert r.headers["content-type"] == "application/problem+json"


def test_token_de_servico_vazio_recusa_tudo(cfg):
    cfg.token_servico = type(cfg.token_servico)("")
    r = cliente_http(cfg, ClienteSimulado([BOA])).post(
        "/v1/fatos/extracoes", json=CORPO, headers={"Authorization": "Bearer "}
    )
    assert r.status_code == 401


def test_extracao_devolve_fatos_validados_em_camel_case(cfg):
    r = cliente_http(cfg, ClienteSimulado([BOA])).post("/v1/fatos/extracoes", json=CORPO, headers=AUTH)
    assert r.status_code == 200, r.text
    corpo = r.json()
    assert corpo["versaoPrompt"] == "extrair-fatos@v2"
    assert corpo["tentativas"] == 1
    assert corpo["modelo"] == "simulado"
    assert corpo["fatos"][0]["atleta"] == "Renan Sá"


def test_resposta_malformada_nao_chega_ao_backend(cfg):
    r = cliente_http(cfg, ClienteSimulado(['{"fatos":', "não é json"])).post(
        "/v1/fatos/extracoes", json=CORPO, headers=AUTH
    )
    assert r.status_code == 502
    assert r.json()["type"] == "/problemas/resposta-da-ia-rejeitada"
    assert "fatos" not in r.json()


def test_recusa_do_modelo_e_502_sem_nova_tentativa(cfg):
    simulado = ClienteSimulado([RECUSA, BOA])
    r = cliente_http(cfg, simulado).post("/v1/fatos/extracoes", json=CORPO, headers=AUTH)
    assert r.status_code == 502
    assert r.json()["type"] == "/problemas/ia-recusou"
    assert len(simulado.pedidos) == 1


def test_entrada_invalida_e_400_sem_ecoar_o_texto(cfg):
    r = cliente_http(cfg, ClienteSimulado()).post(
        "/v1/fatos/extracoes",
        json={**CORPO, "fonte": {"nome": "J", "tipo": "BLOG"}, "extra": 1},
        headers=AUTH,
    )
    assert r.status_code == 400
    assert "fonte.tipo" in r.json()["detail"]
    assert TEXTO not in r.text


def test_relatorio(cfg):
    corpo = {
        "adversario": "Real Planalto",
        "secoes": [
            {
                "codigo": "CARTOES",
                "titulo": "Cartões",
                "itens": [
                    {"id": "f1", "descricao": "Renan Sá suspenso: 3 amarelos.", "selo": "CONFIRMADO_OFICIAL"}
                ],
            }
        ],
    }
    resposta = {
        "secoes": [
            {
                "codigo": "CARTOES",
                "paragrafos": [{"texto": "Renan Sá cumpre suspensão pelo 3º amarelo.", "citacoes": ["f1"]}],
            }
        ]
    }
    r = cliente_http(cfg, ClienteSimulado([resposta])).post("/v1/relatorios", json=corpo, headers=AUTH)
    assert r.status_code == 200, r.text
    assert r.json()["secoes"][0]["codigo"] == "CARTOES"
    assert r.json()["secoes"][0]["paragrafos"][0]["citacoes"] == ["f1"]
    assert r.json()["versaoPrompt"] == "gerar-relatorio@v4"


def test_token_nao_aparece_na_saude(cfg):
    assert TOKEN not in cliente_http(cfg, ClienteSimulado()).get("/saude").text


def test_token_curto_e_recusado_na_configuracao():
    import pytest
    from pydantic import SecretStr, ValidationError

    from ia_service.config import Configuracao

    with pytest.raises(ValidationError, match="16 caracteres"):
        Configuracao(token_servico=SecretStr("curto"))
