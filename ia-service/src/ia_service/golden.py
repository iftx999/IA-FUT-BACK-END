"""Golden set: casos fixos rodados a cada mudança de prompt ou modelo, com resultado comparável.

    python -m ia_service.golden                       # LLM simulado (CI): respostas gravadas nos casos
    IA_PROVEDOR=anthropic python -m ia_service.golden # LLM real (local; usa a chave do ambiente e custa)

Cada execução grava golden/resultados/<data>-<provedor>-<modelo>.json com as versões dos prompts, para
comparar modelos e prompts lado a lado. Casos "soSimulado" testam a rejeição e só rodam no simulado.
"""

import argparse
import json
import sys
from dataclasses import asdict, dataclass, field
from datetime import UTC, datetime
from pathlib import Path
from typing import Any

from pydantic import BaseModel

from ia_service.config import Configuracao
from ia_service.execucao import Executor, RespostaRejeitada
from ia_service.llm.base import ClienteLLM, ProvedorIndisponivel, RespostaRecusada
from ia_service.llm.fabrica import criar_cliente
from ia_service.llm.simulado import ClienteSimulado
from ia_service.prompts import RepositorioDePrompts
from ia_service.tarefas import cenario, extracao, relatorio


@dataclass
class ResultadoDoCaso:
    id: str
    tarefa: str
    passou: bool
    tentativas: int | None
    falhas: list[str] = field(default_factory=list)


def carregar_casos(pasta: Path) -> list[dict[str, Any]]:
    # golden/resultados/ guarda as execuções, não casos.
    arquivos = sorted(p for p in pasta.glob("*/*.json") if p.parent.name != "resultados")
    return [json.loads(p.read_text(encoding="utf-8")) for p in arquivos]


def _executar(executor: Executor, caso: dict[str, Any]) -> tuple[BaseModel, int]:
    if caso["tarefa"] == extracao.TAREFA:
        req_e = extracao.ExtracaoRequisicao.model_validate(caso["entrada"])
        r_e = executor.executar(
            extracao.TAREFA,
            extracao.SaidaExtracao,
            extracao.variaveis(req_e),
            lambda s: extracao.validar(s, req_e),
            f"golden-{caso['id']}",
        )
        return r_e.saida, r_e.tentativas
    if caso["tarefa"] == cenario.TAREFA:
        req_c = cenario.ExplicacaoRequisicao.model_validate(caso["entrada"])
        r_c = executor.executar(
            cenario.TAREFA,
            cenario.SaidaExplicacao,
            cenario.variaveis(req_c),
            lambda s: cenario.validar(s, req_c),
            f"golden-{caso['id']}",
        )
        return r_c.saida, r_c.tentativas
    req_r = relatorio.RelatorioRequisicao.model_validate(caso["entrada"])
    r_r = executor.executar(
        relatorio.TAREFA,
        relatorio.SaidaRelatorio,
        relatorio.variaveis(req_r),
        lambda s: relatorio.validar(s, req_r),
        f"golden-{caso['id']}",
    )
    return r_r.saida, r_r.tentativas


def _bate(fato: dict[str, Any], esperado: dict[str, Any]) -> bool:
    for chave, valor in esperado.items():
        atual = fato.get(chave)
        if chave == "atleta":
            if not atual or str(valor).casefold() not in str(atual).casefold():
                return False
        elif chave == "atletaExato":
            if not fato.get("atleta") or str(valor).casefold() != str(fato["atleta"]).casefold():
                return False
        elif atual != valor:
            return False
    return True


def conferir(caso: dict[str, Any], saida: BaseModel | None, tentativas: int | None) -> list[str]:
    espera = caso["espera"]
    falhas: list[str] = []
    if espera["resultado"] == "rejeitada":
        return [] if saida is None else ["esperava rejeição, mas a resposta foi aceita"]
    if saida is None:
        return ["esperava resposta aceita, mas foi rejeitada"]
    if "tentativas" in espera and tentativas != espera["tentativas"]:
        falhas.append(f"tentativas: {tentativas}, esperado {espera['tentativas']}")
    dados = saida.model_dump()
    if caso["tarefa"] == extracao.TAREFA:
        fatos = dados["fatos"]
        falhas += [
            f"faltou o fato {e}" for e in espera.get("fatos", []) if not any(_bate(f, e) for f in fatos)
        ]
        falhas += [
            f"fato proibido {p}" for p in espera.get("proibidos", []) if any(_bate(f, p) for f in fatos)
        ]
        if "maxFatos" in espera and len(fatos) > espera["maxFatos"]:
            falhas.append(f"{len(fatos)} fatos, máximo {espera['maxFatos']}")
    else:
        secoes = [dados] if caso["tarefa"] == cenario.TAREFA else dados["secoes"]
        paragrafos = [p for s in secoes for p in s["paragrafos"]]
        citados = {c for p in paragrafos for c in p["citacoes"]}
        falhas += [f"não citou o fato {c}" for c in espera.get("cita", []) if c not in citados]
        if "maxParagrafos" in espera and len(paragrafos) > espera["maxParagrafos"]:
            falhas.append(f"{len(paragrafos)} parágrafos, máximo {espera['maxParagrafos']}")
    return falhas


def rodar(cfg: Configuracao, cliente_real: ClienteLLM | None = None) -> dict[str, Any]:
    prompts = RepositorioDePrompts(cfg.pasta_prompts)
    simulado = cliente_real is None and cfg.provedor == "simulado"
    real = None if simulado else (cliente_real or criar_cliente(cfg))
    resultados: list[ResultadoDoCaso] = []
    for caso in carregar_casos(cfg.pasta_golden):
        if caso.get("soSimulado") and not simulado:
            continue
        cliente = ClienteSimulado(caso.get("respostasSimuladas", [])) if real is None else real
        executor = Executor(cliente, prompts, cfg.novas_tentativas)
        saida: BaseModel | None = None
        tentativas: int | None = None
        try:
            saida, tentativas = _executar(executor, caso)
        except RespostaRejeitada as e:
            tentativas = e.tentativas
        except (RespostaRecusada, ProvedorIndisponivel) as e:
            resultados.append(ResultadoDoCaso(caso["id"], caso["tarefa"], False, None, [type(e).__name__]))
            continue
        falhas = conferir(caso, saida, tentativas)
        resultados.append(ResultadoDoCaso(caso["id"], caso["tarefa"], not falhas, tentativas, falhas))
    return {
        "executadoEm": datetime.now(UTC).isoformat(timespec="seconds"),
        "provedor": "simulado" if simulado else cfg.provedor,
        "modelo": "simulado" if simulado else cfg.modelo,
        "esforco": None if simulado else cfg.esforco,
        "prompts": prompts.versoes(),
        "aprovados": sum(r.passou for r in resultados),
        "total": len(resultados),
        "casos": [asdict(r) for r in resultados],
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter
    )
    parser.add_argument("--sem-gravar", action="store_true", help="não grava o arquivo de resultado")
    args = parser.parse_args(argv)
    cfg = Configuracao()
    relatorio_final = rodar(cfg)
    for c in relatorio_final["casos"]:
        marca = "ok " if c["passou"] else "FALHOU"
        print(f"{marca:7}{c['tarefa']:17}{c['id']:34}tentativas={c['tentativas']}  {'; '.join(c['falhas'])}")
    print(
        f"\n{relatorio_final['aprovados']}/{relatorio_final['total']} casos · "
        f"{relatorio_final['provedor']} {relatorio_final['modelo']} · {relatorio_final['prompts']}"
    )
    if not args.sem_gravar:
        pasta = cfg.pasta_golden / "resultados"
        pasta.mkdir(exist_ok=True)
        nome = f"{relatorio_final['executadoEm'][:19].replace(':', '')}-{relatorio_final['provedor']}-"
        arquivo = pasta / f"{nome}{relatorio_final['modelo']}.json"
        arquivo.write_text(json.dumps(relatorio_final, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"resultado em {arquivo}")
    return 0 if relatorio_final["aprovados"] == relatorio_final["total"] else 1


if __name__ == "__main__":
    sys.exit(main())
