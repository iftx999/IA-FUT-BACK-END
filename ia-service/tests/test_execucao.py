import pytest

from ia_service.execucao import Executor, RespostaRejeitada
from ia_service.llm.simulado import ClienteSimulado
from ia_service.prompts import RepositorioDePrompts
from ia_service.tarefas import extracao

REQ = extracao.ExtracaoRequisicao.model_validate(
    {"texto": "O zagueiro Renan Sá está suspenso.", "fonte": {"nome": "J", "tipo": "IMPRENSA"}}
)
BOA = {
    "fatos": [
        {
            "tipo": "SUSPENSAO",
            "atleta": "Renan Sá",
            "time": None,
            "descricao": "Suspenso.",
            "valor": None,
            "trecho": "Renan Sá está suspenso",
            "certeza": "AFIRMADO",
        }
    ]
}
INVENTADA = {
    "fatos": [
        {
            "tipo": "LESAO",
            "atleta": "Renan Sá",
            "time": None,
            "descricao": "Lesão.",
            "valor": None,
            "trecho": "Renan Sá rompeu o ligamento",
            "certeza": "AFIRMADO",
        }
    ]
}


def executar(prompts: RepositorioDePrompts, respostas: list, novas: int = 1):
    cliente = ClienteSimulado(respostas)
    executor = Executor(cliente, prompts, novas)
    r = executor.executar(
        extracao.TAREFA,
        extracao.SaidaExtracao,
        extracao.variaveis(REQ),
        lambda s: extracao.validar(s, REQ),
        "req-1",
    )
    return r, cliente


def test_resposta_valida_na_primeira(prompts):
    r, cliente = executar(prompts, [BOA])
    assert r.tentativas == 1
    assert r.saida.fatos[0].atleta == "Renan Sá"
    assert r.versao_prompt == "extrair-fatos@v2"
    assert len(cliente.pedidos) == 1


def test_formato_quebrado_e_refeito_com_os_motivos(prompts):
    r, cliente = executar(prompts, ['{"fatos": [', BOA])
    assert r.tentativas == 2
    segundo = cliente.pedidos[1].usuario
    assert "<validacao>" in segundo
    assert "json_invalid" in segundo
    assert "<validacao>" not in cliente.pedidos[0].usuario


def test_campo_a_mais_ou_tipo_errado_e_rejeitado(prompts):
    errada = {"fatos": [{**BOA["fatos"][0], "tipo": "TRANSFERENCIA", "extra": 1}]}
    with pytest.raises(RespostaRejeitada) as e:
        executar(prompts, [errada, errada])
    assert e.value.tentativas == 2
    assert any("literal_error" in m for m in e.value.motivos)
    assert any("extra_forbidden" in m for m in e.value.motivos)


def test_trecho_inventado_esgota_as_tentativas(prompts):
    with pytest.raises(RespostaRejeitada) as e:
        executar(prompts, [INVENTADA, INVENTADA, BOA], novas=1)
    assert "não está no texto" in e.value.motivos[0]


def test_numero_de_tentativas_e_configuravel(prompts):
    with pytest.raises(RespostaRejeitada) as e:
        executar(prompts, [INVENTADA], novas=0)
    assert e.value.tentativas == 1
    r, _ = executar(prompts, [INVENTADA, INVENTADA, BOA], novas=2)
    assert r.tentativas == 3


def test_motivo_de_formato_nao_repete_o_valor_recebido(prompts):
    segredo = "valor-que-nao-pode-vazar"
    errada = {"fatos": [{**BOA["fatos"][0], "certeza": segredo}]}
    with pytest.raises(RespostaRejeitada) as e:
        executar(prompts, [errada, errada])
    assert segredo not in " ".join(e.value.motivos)


def test_resposta_vazia_e_rejeitada(prompts):
    with pytest.raises(RespostaRejeitada) as e:
        executar(prompts, ["", "  "])
    assert e.value.motivos == ["resposta vazia ou cortada"]
