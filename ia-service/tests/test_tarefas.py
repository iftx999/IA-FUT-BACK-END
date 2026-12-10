from ia_service.tarefas import extracao, relatorio
from ia_service.tarefas.texto import normalizar, numeros


def req_extracao(texto: str) -> extracao.ExtracaoRequisicao:
    return extracao.ExtracaoRequisicao.model_validate(
        {"texto": texto, "fonte": {"nome": "J", "tipo": "OFICIAL"}}
    )


def fato(**kw) -> extracao.FatoExtraidoLlm:
    base = {
        "tipo": "LESAO",
        "atleta": "Diego",
        "time": None,
        "descricao": "Lesão.",
        "valor": None,
        "trecho": "x",
        "certeza": "AFIRMADO",
    }
    return extracao.FatoExtraidoLlm.model_validate({**base, **kw})


def test_trecho_aceita_diferenca_de_aspas_espacos_e_maiusculas():
    req = req_extracao("O técnico disse: “Diego   está fora”.\nNada mais.")
    saida = extracao.SaidaExtracao(fatos=[fato(trecho='o técnico disse: "diego está fora"')])
    assert extracao.validar(saida, req) == []


def test_trecho_fora_do_texto_e_fato_sem_sujeito_sao_rejeitados():
    req = req_extracao("Diego está fora.")
    saida = extracao.SaidaExtracao(
        fatos=[fato(trecho="Diego rompeu"), fato(trecho="Diego está fora", atleta=None)]
    )
    motivos = extracao.validar(saida, req)
    assert any("fatos.0.trecho" in m for m in motivos)
    assert any("fatos.1: fato do tipo LESAO precisa de atleta ou time" in m for m in motivos)
    assert (
        extracao.validar(
            extracao.SaidaExtracao(
                fatos=[fato(tipo="MUDANCA_TATICA", atleta=None, time="X", trecho="Diego")]
            ),
            req,
        )
        == []
    )


DOSSIE = relatorio.RelatorioRequisicao.model_validate(
    {
        "adversario": "X",
        "secoes": [
            {
                "codigo": "CARTOES",
                "titulo": "Cartões",
                "itens": [
                    {"id": "f1", "descricao": "Renan pendurado com 2 amarelos.", "selo": "CONFIRMADO_OFICIAL"}
                ],
            },
            {
                "codigo": "COMO_JOGA",
                "titulo": "Como joga",
                "itens": [{"id": "m1", "descricao": "Média de 1,5 gol por jogo.", "selo": "NAO_CONFIRMADO"}],
            },
        ],
    }
)


def saida(
    texto: str, citacoes: list[str], extra: list[dict[str, object]] | None = None
) -> relatorio.SaidaRelatorio:
    secoes: list[dict[str, object]] = [
        {"codigo": "CARTOES", "paragrafos": [{"texto": texto, "citacoes": citacoes}]},
        {"codigo": "COMO_JOGA", "paragrafos": [{"texto": "Faz 1,5 gol por jogo.", "citacoes": ["m1"]}]},
    ]
    return relatorio.SaidaRelatorio.model_validate({"secoes": secoes + (extra or [])})


def test_relatorio_valido_com_numeros_dos_itens_citados():
    assert (
        relatorio.validar(saida("Renan tem 2 amarelos; o time faz 1.5 gol por jogo.", ["f1", "m1"]), DOSSIE)
        == []
    )


def test_relatorio_rejeita_sem_citacao_citacao_desconhecida_e_numero_inventado():
    assert "sem citação" in relatorio.validar(saida("Renan está pendurado.", []), DOSSIE)[0]
    assert "f9" in relatorio.validar(saida("Renan.", ["f9"]), DOSSIE)[0]
    assert "(3)" in relatorio.validar(saida("Renan tem 3 amarelos.", ["f1"]), DOSSIE)[0]
    # O número precisa estar no item citado pelo parágrafo, não em qualquer item do dossiê.
    assert "1.5" in relatorio.validar(saida("Renan e 1,5 gol.", ["f1"]), DOSSIE)[0]


def test_relatorio_escreve_exatamente_as_secoes_pedidas():
    so_uma = relatorio.SaidaRelatorio.model_validate(
        {"secoes": [{"codigo": "CARTOES", "paragrafos": [{"texto": "Renan.", "citacoes": ["f1"]}]}]}
    )
    assert "faltou escrever COMO_JOGA" in relatorio.validar(so_uma, DOSSIE)[0]
    extra = [{"codigo": "BOLA_PARADA", "paragrafos": [{"texto": "Renan.", "citacoes": ["f1"]}]}]
    assert "seção não pedida (BOLA_PARADA)" in relatorio.validar(saida("Renan.", ["f1"], extra), DOSSIE)[0]
    repetida = [{"codigo": "CARTOES", "paragrafos": [{"texto": "Renan.", "citacoes": ["f1"]}]}]
    assert "repetida" in relatorio.validar(saida("Renan.", ["f1"], repetida), DOSSIE)[0]
    vazia = relatorio.SaidaRelatorio.model_validate(
        {"secoes": [{"codigo": "CARTOES", "paragrafos": []}, {"codigo": "COMO_JOGA", "paragrafos": []}]}
    )
    assert "sem parágrafo" in relatorio.validar(vazia, DOSSIE)[0]
    longo = "Renan " * 200
    assert "passa de" in relatorio.validar(saida(longo, ["f1"]), DOSSIE)[0]


def test_dossie_entra_no_prompt_por_secao_com_id_e_selo():
    v = relatorio.variaveis(DOSSIE)
    assert "### CARTOES · Cartões\n[f1] (confirmado oficial) Renan pendurado com 2 amarelos." in v["dossie"]
    assert "[m1] (não confirmado)" in v["dossie"]
    assert v["secoes"] == "CARTOES, COMO_JOGA"
    vazio = relatorio.RelatorioRequisicao.model_validate({"adversario": "X", "secoes": []})
    assert relatorio.variaveis(vazio)["dossie"] == "(nenhum item)"


def test_normalizacao():
    assert normalizar(" A\n\tB — “c” ") == 'a b - "c"'
    assert numeros("4-3-3, 1,5 e 10") == {"4", "3", "1.5", "10"}


def test_trecho_longo_e_rejeitado_mesmo_estando_no_texto():
    longo = "Diego está fora " + "por muitos motivos " * 20
    req = req_extracao(longo)
    motivos = extracao.validar(extracao.SaidaExtracao(fatos=[fato(trecho=longo.strip())]), req)
    assert any("300 caracteres" in m for m in motivos)


def test_simulado_redige_rascunho_literal_que_passa_na_validacao():
    from ia_service.llm.base import PedidoLLM

    pedido = PedidoLLM(
        relatorio.TAREFA,
        "gerar-relatorio@v2",
        "",
        "Adversário: X\n<dossie>\n" + relatorio.variaveis(DOSSIE)["dossie"] + "\n</dossie>",
    )
    saida = relatorio.SaidaRelatorio.simulada(pedido)
    assert [s.codigo for s in saida.secoes] == ["CARTOES", "COMO_JOGA"]
    assert saida.secoes[1].paragrafos[0].texto == "Não confirmado: Média de 1,5 gol por jogo."
    assert relatorio.validar(saida, DOSSIE) == []


def test_sugestao_do_cruzamento_precisa_de_item_calculado_do_cruzamento():
    req = relatorio.RelatorioRequisicao.model_validate(
        {
            "adversario": "X",
            "secoes": [
                {
                    "codigo": "CARTOES",
                    "titulo": "Cartões",
                    "itens": [{"id": "C1", "descricao": "Caio suspenso.", "selo": "CONFIRMADO_OFICIAL"}],
                },
                {
                    "codigo": "CRUZAMENTO",
                    "titulo": "Cruzamento",
                    "itens": [
                        {
                            "id": "X1",
                            "descricao": "Rossi enfrenta Ivo, que entra no lugar de Caio.",
                            "selo": "NAO_CONFIRMADO",
                            "tipo": "VANTAGEM",
                        }
                    ],
                },
            ],
        }
    )

    def com(citacoes: list[str]) -> relatorio.SaidaRelatorio:
        return relatorio.SaidaRelatorio.model_validate(
            {
                "secoes": [
                    {"codigo": "CARTOES", "paragrafos": [{"texto": "Caio fora.", "citacoes": ["C1"]}]},
                    {
                        "codigo": "CRUZAMENTO",
                        "paragrafos": [{"texto": "Vale explorar o lado.", "citacoes": citacoes}],
                    },
                ]
            }
        )

    assert relatorio.validar(com(["X1", "C1"]), req) == []
    assert "sem item calculado do cruzamento" in relatorio.validar(com(["C1"]), req)[0]
    assert "sem citação" in relatorio.validar(com([]), req)[0]
    # O tipo vai ao prompt junto do selo, e o rascunho simulado continua avisando o que não é confirmado.
    dossie = relatorio.variaveis(req)["dossie"]
    assert "[X1] (não confirmado; vantagem) Rossi enfrenta" in dossie
