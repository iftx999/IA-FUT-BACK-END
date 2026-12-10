"""Executa uma tarefa no LLM: renderiza o prompt, chama o modelo, valida e repete se preciso.

Validação em duas camadas: o formato (modelo Pydantic) e as regras da tarefa (ex.: o trecho citado existe
no texto, a citação existe no dossiê). Resposta que falha volta ao modelo com os motivos, no máximo
`novas_tentativas` vezes; esgotado, a tarefa é rejeitada e nada chega ao back-end.
"""

import logging
import time
from collections.abc import Callable
from dataclasses import dataclass

from pydantic import BaseModel, ValidationError

from ia_service.llm.base import ClienteLLM, PedidoLLM
from ia_service.logs import evento
from ia_service.prompts import RepositorioDePrompts

log = logging.getLogger("ia_service.execucao")


class RespostaRejeitada(Exception):
    """Todas as tentativas vieram fora do formato ou quebraram as regras da tarefa."""

    def __init__(self, motivos: list[str], tentativas: int) -> None:
        super().__init__(f"resposta rejeitada depois de {tentativas} tentativa(s)")
        self.motivos = motivos
        self.tentativas = tentativas


@dataclass(frozen=True)
class Resultado[S: BaseModel]:
    saida: S
    modelo: str
    versao_prompt: str
    tentativas: int


def motivos_de_formato(erro: ValidationError) -> list[str]:
    """Só local e tipo do erro: a mensagem do Pydantic pode repetir o valor recebido."""
    return [
        f"{'.'.join(str(p) for p in e['loc']) or 'raiz'}: {e['type']}"
        for e in erro.errors(include_input=False)
    ][:10]


class Executor:
    def __init__(self, cliente: ClienteLLM, prompts: RepositorioDePrompts, novas_tentativas: int) -> None:
        self._cliente = cliente
        self._prompts = prompts
        self._novas_tentativas = novas_tentativas

    @property
    def cliente(self) -> ClienteLLM:
        return self._cliente

    def executar[S: BaseModel](
        self,
        tarefa: str,
        formato: type[S],
        variaveis: dict[str, str],
        validar: Callable[[S], list[str]],
        requisicao_id: str,
    ) -> Resultado[S]:
        prompt = self._prompts.atual(tarefa)
        pedido = prompt.renderizar(**variaveis)
        motivos: list[str] = []
        total = self._novas_tentativas + 1
        for tentativa in range(1, total + 1):
            atual = pedido if not motivos else _com_motivos(pedido, motivos)
            inicio = time.perf_counter()
            saida_llm = self._cliente.gerar(atual, formato)
            duracao_ms = round((time.perf_counter() - inicio) * 1000)
            motivos = self._validar(saida_llm.texto, formato, validar)
            evento(
                log,
                "llm.chamada",
                requisicaoId=requisicao_id,
                tarefa=tarefa,
                provedor=self._cliente.provedor,
                modelo=saida_llm.modelo,
                versaoPrompt=prompt.versao,
                tentativa=tentativa,
                duracaoMs=duracao_ms,
                tokensEntrada=saida_llm.tokens_entrada,
                tokensSaida=saida_llm.tokens_saida,
                resultado="aceita" if not motivos else "rejeitada",
                motivos=motivos,
            )
            if not motivos:
                return Resultado(
                    saida=formato.model_validate_json(saida_llm.texto),
                    modelo=saida_llm.modelo,
                    versao_prompt=prompt.versao,
                    tentativas=tentativa,
                )
        raise RespostaRejeitada(motivos, total)

    @staticmethod
    def _validar[S: BaseModel](texto: str, formato: type[S], validar: Callable[[S], list[str]]) -> list[str]:
        if not texto.strip():
            return ["resposta vazia ou cortada"]
        try:
            saida = formato.model_validate_json(texto)
        except ValidationError as e:
            return motivos_de_formato(e)
        return validar(saida)


def _com_motivos(pedido: PedidoLLM, motivos: list[str]) -> PedidoLLM:
    aviso = (
        "\n\n<validacao>\nA resposta anterior foi rejeitada pela validação automática:\n- "
        + "\n- ".join(motivos)
        + "\nResponda de novo, no mesmo formato, corrigindo esses pontos.\n</validacao>"
    )
    return PedidoLLM(
        tarefa=pedido.tarefa,
        versao_prompt=pedido.versao_prompt,
        sistema=pedido.sistema,
        usuario=pedido.usuario + aviso,
    )
