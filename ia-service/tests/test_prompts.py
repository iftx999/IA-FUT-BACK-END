import pytest

from ia_service.prompts import RepositorioDePrompts, ler


def test_vale_a_maior_versao_e_ela_vai_para_o_pedido(tmp_path):
    pasta = tmp_path / "resumir"
    pasta.mkdir()
    for n in (1, 2, 10):
        (pasta / f"v{n}.md").write_text(
            f"---\nversao: {n}\ntarefa: resumir\n---\n"
            f"## Sistema\nSeja breve (v{n}).\n## Usuario\nTexto: $texto\n",
            encoding="utf-8",
        )
    repo = RepositorioDePrompts(tmp_path)
    pedido = repo.atual("resumir").renderizar(texto="{json: 1}")
    assert pedido.versao_prompt == "resumir@v10"
    assert pedido.sistema == "Seja breve (v10)."
    assert pedido.usuario == "Texto: {json: 1}"
    assert repo.versoes() == {"resumir": "resumir@v10"}


def test_arquivo_mal_formado_falha(tmp_path):
    arquivo = tmp_path / "v1.md"
    arquivo.write_text("---\nversao: 2\ntarefa: x\n---\n## Sistema\na\n## Usuario\nb\n", encoding="utf-8")
    with pytest.raises(ValueError, match="versao 2"):
        ler(arquivo)
    arquivo.write_text("---\nversao: 1\ntarefa: x\n---\n## Sistema\na\n", encoding="utf-8")
    with pytest.raises(ValueError, match="seções"):
        ler(arquivo)


def test_variavel_faltando_falha(prompts):
    with pytest.raises(KeyError):
        prompts.atual("extrair-fatos").renderizar(texto="x")


def test_prompts_do_repositorio_carregam(prompts):
    assert prompts.versoes() == {
        "explicar-cenario": "explicar-cenario@v1",
        "extrair-fatos": "extrair-fatos@v2",
        "gerar-relatorio": "gerar-relatorio@v4",
    }
