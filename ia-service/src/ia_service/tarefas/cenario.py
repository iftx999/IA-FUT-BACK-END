"""Explicar o cenário do clube na tabela, já calculado pelo back-end (T033).

O LLM não calcula nem opina sobre chance. Todo parágrafo cita itens do cálculo e:

- só usa números que estão nos itens citados, em algarismos ou por extenso;
- só afirma "garantido" ou "impossível" se um item citado afirma, ou junto dos pontos que ele exige;
- nunca fala em probabilidade, que o sistema não calcula.

O back-end repete a mesma regra em ``ValidacaoDaExplicacao``.
"""

import re
import unicodedata
from typing import TYPE_CHECKING

from pydantic import Field

from ia_service.contratos import Metadados, ModeloDaApi, ModeloDoLlm
from ia_service.tarefas.relatorio import Paragrafo, ParagrafoLlm
from ia_service.tarefas.texto import numeros

if TYPE_CHECKING:
    from ia_service.llm.base import PedidoLLM

TAREFA = "explicar-cenario"
MAX_PARAGRAFOS = 6
TAMANHO_MAXIMO_PARAGRAFO = 800

_ITEM = re.compile(r"^\[([^\]]+)\] (.+)$")
# Radical no texto, afirmação no item e a condição de pontos que também sustenta a certeza.
_CERTEZAS = (
    ("garant", "ja garantido", re.compile(r"com (\d+) pontos? ou mais, fica garantido")),
    ("imposs", "ja impossivel", re.compile(r"com menos de (\d+) pontos?, fica impossivel")),
)
_PROIBIDOS = ("%", "probab", "provav", "por cento", "favorit")
_POR_EXTENSO = {
    "dois": "2",
    "duas": "2",
    "tres": "3",
    "quatro": "4",
    "cinco": "5",
    "seis": "6",
    "sete": "7",
    "oito": "8",
    "nove": "9",
    "dez": "10",
    "onze": "11",
    "doze": "12",
    "treze": "13",
    "quatorze": "14",
    "catorze": "14",
    "quinze": "15",
    "dezesseis": "16",
    "dezessete": "17",
    "dezoito": "18",
    "dezenove": "19",
    "vinte": "20",
    "trinta": "30",
}


class ItemDoCenario(ModeloDaApi):
    id: str = Field(min_length=1, max_length=16)
    descricao: str = Field(min_length=1, max_length=2000)


class ExplicacaoRequisicao(ModeloDaApi):
    time: str = Field(min_length=1, max_length=120)
    competicao: str = Field(min_length=1, max_length=160)
    itens: list[ItemDoCenario] = Field(min_length=1, max_length=40)


class SaidaExplicacao(ModeloDoLlm):
    paragrafos: list[ParagrafoLlm]

    @classmethod
    def simulada(cls, pedido: "PedidoLLM") -> "SaidaExplicacao":
        """LLM simulado (local e CI): as primeiras frases do cálculo, cada uma num parágrafo."""
        achados = [m for linha in pedido.usuario.splitlines() if (m := _ITEM.match(linha))]
        return cls(
            paragrafos=[
                ParagrafoLlm(texto=m.group(2), citacoes=[m.group(1)]) for m in achados[:MAX_PARAGRAFOS]
            ]
        )


class ExplicacaoResposta(Metadados):
    paragrafos: list[Paragrafo]


def variaveis(req: ExplicacaoRequisicao) -> dict[str, str]:
    return {
        "time": req.time,
        "competicao": req.competicao,
        "itens": "\n".join(f"[{i.id}] {' '.join(i.descricao.split())}" for i in req.itens),
    }


def _simplificar(texto: str) -> str:
    sem_acento = "".join(c for c in unicodedata.normalize("NFD", texto) if not unicodedata.combining(c))
    return sem_acento.lower()


def _numeros(texto: str) -> set[str]:
    palavras = re.findall(r"[a-z]+", _simplificar(texto))
    return numeros(texto) | {_POR_EXTENSO[p] for p in palavras if p in _POR_EXTENSO}


def _certeza_indevida(texto: str, citado: str) -> bool:
    escritos = _numeros(texto)
    return any(
        radical in texto and afirmada not in citado and escritos.isdisjoint(condicao.findall(citado))
        for radical, afirmada, condicao in _CERTEZAS
    )


def validar(saida: SaidaExplicacao, req: ExplicacaoRequisicao) -> list[str]:
    itens = {i.id: i.descricao for i in req.itens}
    if not saida.paragrafos:
        return ["paragrafos: a explicação veio vazia"]
    motivos: list[str] = []
    if len(saida.paragrafos) > MAX_PARAGRAFOS:
        motivos.append(f"paragrafos: no máximo {MAX_PARAGRAFOS}")
    for i, p in enumerate(saida.paragrafos):
        onde = f"paragrafos.{i}"
        if not p.texto.strip() or len(p.texto) > TAMANHO_MAXIMO_PARAGRAFO:
            motivos.append(f"{onde}.texto: vazio ou com mais de {TAMANHO_MAXIMO_PARAGRAFO} caracteres")
            continue
        if not p.citacoes:
            motivos.append(f"{onde}: sem citação")
            continue
        desconhecidas = [c for c in p.citacoes if c not in itens]
        if desconhecidas:
            motivos.append(f"{onde}: cita item que não está no cálculo ({', '.join(desconhecidas[:3])})")
            continue
        citado = " ".join(itens[c] for c in p.citacoes)
        inventados = sorted(_numeros(p.texto) - _numeros(citado))
        if inventados:
            motivos.append(f"{onde}: número que não está nos itens citados ({', '.join(inventados[:3])})")
        texto, base = _simplificar(p.texto), _simplificar(citado)
        if _certeza_indevida(texto, base):
            motivos.append(f"{onde}: afirma garantia ou impossibilidade que os itens citados não dão")
        if any(proibido in texto for proibido in _PROIBIDOS):
            motivos.append(f"{onde}: não fale em probabilidade; o cálculo não traz isso")
    return motivos
