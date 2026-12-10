"""Prompts versionados em arquivo: prompts/<tarefa>/v<N>.md. Vale a maior versão.

Formato: cabeçalho YAML (versao, tarefa, descricao) entre linhas "---", depois as seções "## Sistema" e
"## Usuario". Variáveis no estilo $nome (string.Template), para não brigar com as chaves do JSON.
Mudou o prompt? Crie v<N+1>.md e rode o golden set: a versão vai para o log e para a resposta.
"""

import re
from dataclasses import dataclass
from pathlib import Path
from string import Template

import yaml

from ia_service.llm.base import PedidoLLM

_SECAO = re.compile(r"^## (Sistema|Usuario)\s*$", re.MULTILINE)


@dataclass(frozen=True)
class Prompt:
    tarefa: str
    versao: str
    descricao: str
    sistema: Template
    usuario: Template

    def renderizar(self, **variaveis: str) -> PedidoLLM:
        return PedidoLLM(
            tarefa=self.tarefa,
            versao_prompt=self.versao,
            sistema=self.sistema.substitute(variaveis),
            usuario=self.usuario.substitute(variaveis),
        )


def ler(arquivo: Path) -> Prompt:
    texto = arquivo.read_text(encoding="utf-8")
    partes = texto.split("---", 2)
    if len(partes) < 3 or partes[0].strip():
        raise ValueError(f"{arquivo.name}: falta o cabeçalho entre '---'")
    cabecalho = yaml.safe_load(partes[1]) or {}
    corpo = partes[2]
    secoes = _SECAO.split(corpo)
    blocos = {secoes[i]: secoes[i + 1].strip() for i in range(1, len(secoes) - 1, 2)}
    if set(blocos) != {"Sistema", "Usuario"}:
        raise ValueError(f"{arquivo.name}: precisa das seções '## Sistema' e '## Usuario'")
    versao = str(cabecalho.get("versao", ""))
    if f"v{versao}" != arquivo.stem:
        raise ValueError(f"{arquivo.name}: o cabeçalho diz versao {versao}")
    return Prompt(
        tarefa=str(cabecalho["tarefa"]),
        versao=f"{cabecalho['tarefa']}@v{versao}",
        descricao=str(cabecalho.get("descricao", "")),
        sistema=Template(blocos["Sistema"]),
        usuario=Template(blocos["Usuario"]),
    )


class RepositorioDePrompts:
    def __init__(self, pasta: Path) -> None:
        self._pasta = pasta
        self._cache: dict[str, Prompt] = {}

    def atual(self, tarefa: str) -> Prompt:
        if tarefa not in self._cache:
            arquivos = sorted(
                (self._pasta / tarefa).glob("v*.md"), key=lambda p: int(p.stem.removeprefix("v"))
            )
            if not arquivos:
                raise LookupError(f"sem prompt para a tarefa {tarefa}")
            prompt = ler(arquivos[-1])
            if prompt.tarefa != tarefa:
                raise ValueError(f"{arquivos[-1]}: tarefa {prompt.tarefa} na pasta {tarefa}")
            self._cache[tarefa] = prompt
        return self._cache[tarefa]

    def versoes(self) -> dict[str, str]:
        return {p.name: self.atual(p.name).versao for p in sorted(self._pasta.iterdir()) if p.is_dir()}
