package br.com.gestaofutebol.carga.adaptadores.web;

import br.com.gestaofutebol.carga.aplicacao.CargaServico.ResultadoDaImportacao;
import java.util.List;

public record ImportacaoDeCargaResposta(int importadas, List<ErroDaImportacaoResposta> erros) {

    public record ErroDaImportacaoResposta(int linha, String mensagem) {}

    static ImportacaoDeCargaResposta de(ResultadoDaImportacao r) {
        return new ImportacaoDeCargaResposta(
                r.importadas(),
                r.erros().stream()
                        .map(e -> new ErroDaImportacaoResposta(e.linha(), e.mensagem()))
                        .toList());
    }
}
