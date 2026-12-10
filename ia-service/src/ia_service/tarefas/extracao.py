"""Extrair fatos de um texto (notícia, nota oficial). Tipos e regras da T022.

Regra principal: todo fato traz o trecho do texto que o sustenta, copiado literalmente e curto (é evidência
interna, não republicação). Trecho que não está no texto é invenção, e a resposta inteira é rejeitada.
"""

from datetime import datetime
from typing import Literal

from pydantic import Field

from ia_service.contratos import Metadados, ModeloDaApi, ModeloDoLlm
from ia_service.tarefas.texto import normalizar

TAREFA = "extrair-fatos"
MAX_FATOS = 30
MAX_TRECHO = 300

TipoDeFatoExtraido = Literal["LESAO", "SUSPENSAO", "RETORNO", "PROVAVEL_ESCALACAO", "MUDANCA_TATICA"]
Certeza = Literal["AFIRMADO", "ESPECULADO"]


class FonteDoTexto(ModeloDaApi):
    nome: str = Field(min_length=1, max_length=120)
    tipo: Literal["OFICIAL", "API_ESPORTIVA", "ESTATISTICA_ABERTA", "IMPRENSA", "DEFINIDA_PELO_CLUBE"]


class ExtracaoRequisicao(ModeloDaApi):
    texto: str = Field(min_length=1, max_length=20000)
    fonte: FonteDoTexto
    time_alvo: str | None = Field(default=None, max_length=80, description="Time de interesse, se houver.")
    publicado_em: datetime | None = None


class FatoExtraidoLlm(ModeloDoLlm):
    tipo: TipoDeFatoExtraido
    atleta: str | None = Field(description="Nome do atleta como aparece no texto, ou null.")
    time: str | None = Field(description="Time citado, ou null.")
    descricao: str = Field(description="O fato em uma frase curta, sem opinião.")
    valor: str | None = Field(
        description="O dado do fato quando houver: formação, escalação, prazo informado. Senão null."
    )
    trecho: str = Field(description="Trecho curto do texto que sustenta o fato, copiado sem alterar.")
    certeza: Certeza = Field(description="AFIRMADO se o texto afirma; ESPECULADO se é possibilidade.")


class SaidaExtracao(ModeloDoLlm):
    fatos: list[FatoExtraidoLlm]

    @classmethod
    def vazio(cls) -> "SaidaExtracao":
        return cls(fatos=[])


class FatoExtraido(ModeloDaApi):
    tipo: TipoDeFatoExtraido
    atleta: str | None
    time: str | None
    descricao: str
    valor: str | None
    trecho: str
    certeza: Certeza


class ExtracaoResposta(Metadados):
    fatos: list[FatoExtraido]


def variaveis(req: ExtracaoRequisicao) -> dict[str, str]:
    return {
        "fonte": f"{req.fonte.nome} ({req.fonte.tipo})",
        "time_alvo": req.time_alvo or "não informado",
        "publicado_em": req.publicado_em.isoformat() if req.publicado_em else "não informado",
        "texto": req.texto,
    }


def validar(saida: SaidaExtracao, req: ExtracaoRequisicao) -> list[str]:
    motivos: list[str] = []
    if len(saida.fatos) > MAX_FATOS:
        motivos.append(f"no máximo {MAX_FATOS} fatos por texto")
    texto = normalizar(req.texto)
    for i, fato in enumerate(saida.fatos):
        if not fato.trecho.strip() or normalizar(fato.trecho) not in texto:
            motivos.append(f"fatos.{i}.trecho: não está no texto, copie o trecho literalmente")
        elif len(fato.trecho) > MAX_TRECHO:
            motivos.append(f"fatos.{i}.trecho: mais de {MAX_TRECHO} caracteres, use só a frase que sustenta")
        if not (fato.atleta or fato.time):
            motivos.append(f"fatos.{i}: fato do tipo {fato.tipo} precisa de atleta ou time")
        if not fato.descricao.strip():
            motivos.append(f"fatos.{i}.descricao: vazia")
        elif len(fato.descricao) > 300:
            motivos.append(f"fatos.{i}.descricao: mais de 300 caracteres")
    return motivos
