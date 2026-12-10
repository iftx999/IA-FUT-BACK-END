"""Redigir o relatório do adversário a partir do dossiê (T025).

O back-end manda as seções do relatório, cada uma com os itens que a sustentam (métricas calculadas por
código e fatos verificados), já com o selo de confiança. Seção sem dado não vem: o back-end escreve
"sem dado" nela. O LLM não calcula nem inventa:

- toda seção pedida volta com pelo menos um parágrafo, e nenhuma seção fora do pedido;
- todo parágrafo cita ao menos um item do dossiê, e toda citação existe;
- todo número escrito aparece em um dos itens citados por aquele parágrafo;
- toda sugestão do cruzamento com o seu elenco (T030) cita ao menos um item calculado do cruzamento.
"""

import re
from typing import TYPE_CHECKING, Literal

from pydantic import Field

from ia_service.contratos import Metadados, ModeloDaApi, ModeloDoLlm
from ia_service.tarefas.texto import numeros

if TYPE_CHECKING:
    from ia_service.llm.base import PedidoLLM

TAREFA = "gerar-relatorio"
TAMANHO_MAXIMO_PARAGRAFO = 800

Selo = Literal["CONFIRMADO_OFICIAL", "IMPRENSA", "NAO_CONFIRMADO"]
TipoDoItem = Literal["RISCO", "ATENCAO", "VANTAGEM"]
CodigoDaSecao = Literal["CARTOES", "LESOES", "ESCALACAO", "COMO_JOGA", "BOLA_PARADA", "CRUZAMENTO"]

_SECAO = re.compile(r"^### ([A-Z_]+) · ")
_ITEM = re.compile(r"^\[([^\]]+)\] \(([^)]+)\) (.+)$")

ROTULO_DO_SELO: dict[str, str] = {
    "CONFIRMADO_OFICIAL": "confirmado oficial",
    "IMPRENSA": "imprensa, confirmado por mais de uma fonte",
    "NAO_CONFIRMADO": "não confirmado",
}
ROTULO_DO_TIPO: dict[str, str] = {
    "RISCO": "risco",
    "ATENCAO": "ponto de atenção",
    "VANTAGEM": "vantagem",
}


class ItemDoDossie(ModeloDaApi):
    id: str = Field(min_length=1, max_length=64)
    descricao: str = Field(min_length=1, max_length=1000)
    selo: Selo
    tipo: TipoDoItem | None = Field(default=None, description="Só nos itens do cruzamento.")


class SecaoDoPedido(ModeloDaApi):
    codigo: CodigoDaSecao
    titulo: str = Field(min_length=1, max_length=60)
    itens: list[ItemDoDossie] = Field(min_length=1, max_length=100)


class RelatorioRequisicao(ModeloDaApi):
    adversario: str = Field(min_length=1, max_length=80)
    partida: str | None = Field(default=None, max_length=160)
    secoes: list[SecaoDoPedido] = Field(max_length=10)


class ParagrafoLlm(ModeloDoLlm):
    texto: str
    citacoes: list[str] = Field(description="Ids dos itens do dossiê que sustentam o parágrafo.")


class SecaoLlm(ModeloDoLlm):
    codigo: str = Field(description="Código da seção pedida (CARTOES, LESOES, ...).")
    paragrafos: list[ParagrafoLlm]


class SaidaRelatorio(ModeloDoLlm):
    secoes: list[SecaoLlm]

    @classmethod
    def vazio(cls) -> "SaidaRelatorio":
        return cls(secoes=[])

    @classmethod
    def simulada(cls, pedido: "PedidoLLM") -> "SaidaRelatorio":
        """LLM simulado (local e CI): rascunho literal do dossiê, um parágrafo por item, citando-o."""
        secoes: list[SecaoLlm] = []
        for linha in pedido.usuario.splitlines():
            if m := _SECAO.match(linha):
                secoes.append(SecaoLlm(codigo=m.group(1), paragrafos=[]))
            elif (m := _ITEM.match(linha)) and secoes:
                aviso = "Não confirmado: " if m.group(2).startswith(ROTULO_DO_SELO["NAO_CONFIRMADO"]) else ""
                secoes[-1].paragrafos.append(ParagrafoLlm(texto=aviso + m.group(3), citacoes=[m.group(1)]))
        return cls(secoes=secoes)


class Paragrafo(ModeloDaApi):
    texto: str
    citacoes: list[str]


class Secao(ModeloDaApi):
    codigo: CodigoDaSecao
    paragrafos: list[Paragrafo]


class RelatorioResposta(Metadados):
    secoes: list[Secao]


def _rotulo(item: ItemDoDossie) -> str:
    selo = ROTULO_DO_SELO[item.selo]
    return f"{selo}; {ROTULO_DO_TIPO[item.tipo]}" if item.tipo else selo


def variaveis(req: RelatorioRequisicao) -> dict[str, str]:
    blocos = []
    for s in req.secoes:
        linhas = [f"[{i.id}] ({_rotulo(i)}) {i.descricao}" for i in s.itens]
        blocos.append(f"### {s.codigo} · {s.titulo}\n" + "\n".join(linhas))
    return {
        "adversario": req.adversario,
        "partida": req.partida or "não informada",
        "secoes": ", ".join(s.codigo for s in req.secoes) or "(nenhuma)",
        "dossie": "\n\n".join(blocos) if blocos else "(nenhum item)",
    }


def validar(saida: SaidaRelatorio, req: RelatorioRequisicao) -> list[str]:
    itens = {i.id: i for s in req.secoes for i in s.itens}
    pedidas = [s.codigo for s in req.secoes]
    do_cruzamento = {i.id for s in req.secoes if s.codigo == "CRUZAMENTO" for i in s.itens}
    motivos: list[str] = []
    vistas: set[str] = set()
    for s, secao in enumerate(saida.secoes):
        if secao.codigo not in pedidas:
            motivos.append(f"secoes.{s}.codigo: seção não pedida ({secao.codigo[:40]})")
            continue
        if secao.codigo in vistas:
            motivos.append(f"secoes.{s}.codigo: seção repetida ({secao.codigo})")
            continue
        vistas.add(secao.codigo)
        if not secao.paragrafos:
            motivos.append(f"secoes.{s}: seção {secao.codigo} sem parágrafo")
        for p, paragrafo in enumerate(secao.paragrafos):
            onde = f"secoes.{s}.paragrafos.{p}"
            do_paragrafo = _validar_paragrafo(paragrafo, itens, onde)
            if (
                not do_paragrafo
                and secao.codigo == "CRUZAMENTO"
                and do_cruzamento.isdisjoint(paragrafo.citacoes)
            ):
                do_paragrafo = [f"{onde}: sugestão sem item calculado do cruzamento (X...) não entra"]
            motivos += do_paragrafo
    faltando = [c for c in pedidas if c not in vistas]
    if faltando:
        motivos.append(f"secoes: faltou escrever {', '.join(faltando)}")
    return motivos


def _validar_paragrafo(paragrafo: ParagrafoLlm, itens: dict[str, ItemDoDossie], onde: str) -> list[str]:
    if not paragrafo.texto.strip():
        return [f"{onde}.texto: vazio"]
    if len(paragrafo.texto) > TAMANHO_MAXIMO_PARAGRAFO:
        return [f"{onde}.texto: passa de {TAMANHO_MAXIMO_PARAGRAFO} caracteres"]
    if not paragrafo.citacoes:
        return [f"{onde}: sem citação; afirmação sem fato não entra"]
    desconhecidas = [c for c in paragrafo.citacoes if c not in itens]
    if desconhecidas:
        return [f"{onde}: cita item que não está no dossiê ({', '.join(desconhecidas[:3])})"]
    permitidos = set().union(*(numeros(itens[c].descricao) for c in paragrafo.citacoes))
    inventados = sorted(numeros(paragrafo.texto) - permitidos)
    if inventados:
        return [f"{onde}: número que não está nos itens citados ({', '.join(inventados[:3])})"]
    return []
