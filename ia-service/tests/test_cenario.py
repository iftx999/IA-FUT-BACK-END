import pytest
from conftest import AUTH, cliente_http

from ia_service.llm.simulado import ClienteSimulado
from ia_service.tarefas import cenario

REQ = cenario.ExplicacaoRequisicao.model_validate(
    {
        "time": "Alvorada",
        "competicao": "Liga",
        "itens": [
            {"id": "c1", "descricao": "Alvorada está em 5º lugar, com 30 pontos e 4 jogos por fazer."},
            {
                "id": "m1",
                "descricao": "Libertadores (até o 4º lugar): ainda possível. Com 40 pontos ou mais, "
                "fica garantido. Com menos de 35 pontos, fica impossível.",
            },
            {"id": "m2", "descricao": "Rebaixamento (até o 16º lugar): já garantido."},
        ],
    }
)


def motivos(texto: str, *citacoes: str) -> list[str]:
    saida = cenario.SaidaExplicacao.model_validate(
        {"paragrafos": [{"texto": texto, "citacoes": list(citacoes)}]}
    )
    return cenario.validar(saida, REQ)


@pytest.mark.parametrize(
    ("texto", "citacoes"),
    [
        ("O time está em 5º, com 30 pontos.", ["c1"]),
        ("Faltam quatro jogos.", ["c1"]),
        ("A permanência está garantida.", ["m2"]),
        ("A vaga ainda é possível.", ["m1"]),
        ("Com 40 pontos, a vaga fica garantida.", ["m1"]),
    ],
)
def test_aceita_o_que_o_calculo_diz(texto, citacoes):
    assert motivos(texto, *citacoes) == []


@pytest.mark.parametrize(
    ("texto", "citacoes", "motivo"),
    [
        ("Pode chegar a 42 pontos.", ["c1"], "número"),
        ("Faltam doze pontos.", ["c1"], "número"),
        ("Está em 5º lugar.", ["m1"], "número"),
        ("A vaga está garantida.", ["m1"], "garantia"),
        ("A vaga é impossível.", ["m1"], "garantia"),
        ("Deve subir, com boa probabilidade.", ["m1"], "probabilidade"),
        ("Tudo certo.", [], "sem citação"),
        ("Tudo certo.", ["x9"], "não está no cálculo"),
        ("  ", ["m1"], "vazio"),
    ],
)
def test_recusa_o_que_o_calculo_nao_diz(texto, citacoes, motivo):
    assert any(motivo in m for m in motivos(texto, *citacoes))


def test_explicacao_vazia_ou_longa_demais():
    assert cenario.validar(cenario.SaidaExplicacao(paragrafos=[]), REQ)
    longa = cenario.SaidaExplicacao.model_validate(
        {"paragrafos": [{"texto": "É possível.", "citacoes": ["m1"]}] * 7}
    )
    assert any("no máximo" in m for m in cenario.validar(longa, REQ))


def test_endpoint_com_o_llm_simulado(cfg):
    http = cliente_http(cfg, ClienteSimulado())
    assert http.post("/v1/cenarios/explicacoes", json={}).status_code == 401
    r = http.post("/v1/cenarios/explicacoes", json=REQ.model_dump(by_alias=True), headers=AUTH)
    assert r.status_code == 200
    corpo = r.json()
    assert corpo["versaoPrompt"] == "explicar-cenario@v1"
    assert [p["citacoes"] for p in corpo["paragrafos"]] == [["c1"], ["m1"], ["m2"]]
