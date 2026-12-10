package br.com.gestaofutebol.verificacao.dominio;

import java.time.Instant;
import java.util.UUID;

/** Uma linha do histórico do fato: o estado depois do evento e o motivo. */
public record HistoricoDoFato(
        UUID fatoId,
        Instant ocorridoEm,
        EventoDoHistorico evento,
        NivelDeConfianca confianca,
        SituacaoDoFato situacao,
        String detalhe) {

    public static final int TAMANHO_MAXIMO_DETALHE = 300;

    public HistoricoDoFato {
        detalhe = detalhe == null
                ? ""
                : detalhe.length() <= TAMANHO_MAXIMO_DETALHE ? detalhe : detalhe.substring(0, TAMANHO_MAXIMO_DETALHE);
    }
}
