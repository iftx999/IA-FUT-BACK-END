package br.com.gestaofutebol.verificacao.adaptadores.web;

import br.com.gestaofutebol.verificacao.aplicacao.ConsultaDeFatos;
import br.com.gestaofutebol.verificacao.dominio.EventoDoHistorico;
import br.com.gestaofutebol.verificacao.dominio.NivelDeConfianca;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import java.time.Instant;
import java.util.List;

/**
 * O fato, as coletas que o trouxeram (da mais recente), o histórico (do mais antigo) e os fatos das
 * outras fontes sobre o mesmo assunto.
 */
public record FatoDetalheResposta(
        FatoVerificadoResposta fato,
        List<ColetaDoFatoResposta> coletas,
        List<HistoricoDoFatoResposta> historico,
        List<FatoVerificadoResposta> relacionados) {

    public record HistoricoDoFatoResposta(
            Instant ocorridoEm,
            EventoDoHistorico evento,
            NivelDeConfianca confianca,
            SituacaoDoFato situacao,
            String detalhe) {}

    static FatoDetalheResposta de(ConsultaDeFatos.Detalhe d) {
        return new FatoDetalheResposta(
                FatoVerificadoResposta.de(d.fato()),
                d.coletas().stream().map(ColetaDoFatoResposta::de).toList(),
                d.historico().stream()
                        .map(h -> new HistoricoDoFatoResposta(
                                h.ocorridoEm(), h.evento(), h.confianca(), h.situacao(), h.detalhe()))
                        .toList(),
                d.relacionados().stream().map(FatoVerificadoResposta::de).toList());
    }
}
