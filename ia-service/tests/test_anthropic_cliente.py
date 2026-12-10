import json

import anthropic
import httpx2
import pytest
from anthropic import DefaultHttpxClient

from ia_service.config import Configuracao
from ia_service.llm.anthropic_cliente import BETA_RESERVA, ClienteAnthropic
from ia_service.llm.base import PedidoLLM, ProvedorIndisponivel, RespostaRecusada
from ia_service.tarefas.extracao import SaidaExtracao

PEDIDO = PedidoLLM(
    tarefa="extrair-fatos", versao_prompt="extrair-fatos@v1", sistema="Regras.", usuario="Texto."
)


def mensagem(texto: str, stop: str = "end_turn", **extra) -> dict:
    return {
        "id": "msg_1",
        "type": "message",
        "role": "assistant",
        "model": "claude-opus-5-5",
        "content": [{"type": "text", "text": texto}],
        "stop_reason": stop,
        "stop_sequence": None,
        "usage": {"input_tokens": 120, "output_tokens": 30},
        **extra,
    }


def cliente(resposta: dict | None = None, status: int = 200, **cfg) -> tuple[ClienteAnthropic, list]:
    pedidos: list[httpx2.Request] = []

    def responder(req: httpx2.Request) -> httpx2.Response:
        pedidos.append(req)
        return httpx2.Response(
            status, json=resposta or {"type": "error", "error": {"type": "api_error", "message": "x"}}
        )

    sdk = anthropic.Anthropic(
        api_key="chave-de-teste",
        base_url="http://anthropic.teste",
        max_retries=0,
        http_client=DefaultHttpxClient(transport=httpx2.MockTransport(responder)),
    )
    return ClienteAnthropic(Configuracao(provedor="anthropic", **cfg), sdk), pedidos


def test_pede_saida_estruturada_com_modelo_e_esforco_da_configuracao_e_reserva_em_recusa():
    c, pedidos = cliente(mensagem('{"fatos": []}'), modelo="claude-sonnet-5-5", esforco="medium")
    saida = c.gerar(PEDIDO, SaidaExtracao)
    assert saida.texto == '{"fatos": []}'
    assert (saida.tokens_entrada, saida.tokens_saida) == (120, 30)
    corpo = json.loads(pedidos[0].content)
    assert corpo["model"] == "claude-sonnet-5-5"
    assert corpo["system"] == "Regras."
    assert corpo["messages"] == [{"role": "user", "content": "Texto."}]
    assert corpo["output_config"]["effort"] == "medium"
    assert corpo["output_config"]["format"]["type"] == "json_schema"
    assert "fatos" in json.dumps(corpo["output_config"]["format"]["schema"])
    assert corpo["fallbacks"] == "default"
    assert BETA_RESERVA in pedidos[0].headers["anthropic-beta"]


def test_sem_reserva_nao_manda_o_parametro():
    c, pedidos = cliente(mensagem('{"fatos": []}'), reserva_em_recusa=False)
    c.gerar(PEDIDO, SaidaExtracao)
    assert "fallbacks" not in json.loads(pedidos[0].content)


def test_recusa_vira_resposta_recusada():
    c, _ = cliente(
        mensagem(
            "", stop="refusal", stop_details={"type": "refusal", "category": "cyber", "explanation": "x"}
        )
    )
    with pytest.raises(RespostaRecusada):
        c.gerar(PEDIDO, SaidaExtracao)


def test_resposta_cortada_volta_vazia_e_fora_do_esquema_volta_crua():
    c, _ = cliente(mensagem('{"fatos": [', stop="max_tokens"))
    assert c.gerar(PEDIDO, SaidaExtracao).texto == ""
    # Fora do esquema: o texto segue cru e quem rejeita é a validação do Executor.
    c, _ = cliente(mensagem('{"outra": 1}'))
    assert c.gerar(PEDIDO, SaidaExtracao).texto == '{"outra": 1}'


def test_erro_da_api_vira_provedor_indisponivel_sem_vazar_detalhe():
    c, _ = cliente(status=529)
    with pytest.raises(ProvedorIndisponivel) as e:
        c.gerar(PEDIDO, SaidaExtracao)
    assert "chave-de-teste" not in str(e.value)
