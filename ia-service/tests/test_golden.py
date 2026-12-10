from ia_service.config import Configuracao
from ia_service.golden import rodar


def test_golden_set_passa_com_o_llm_simulado():
    resultado = rodar(Configuracao(provedor="simulado", novas_tentativas=1))
    falhas = [c for c in resultado["casos"] if not c["passou"]]
    assert falhas == []
    assert resultado["total"] >= 9
    assert resultado["prompts"]["extrair-fatos"] == "extrair-fatos@v2"
