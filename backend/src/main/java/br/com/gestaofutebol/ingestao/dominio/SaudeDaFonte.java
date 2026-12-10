package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Saúde de uma fonte no painel (T019): status, última coleta com sucesso, taxa de falha recente e
 * próxima coleta agendada. Regra pura: pausada é DESATIVADA; ativa cuja última coleta terminada falhou
 * é COM_FALHA; o resto é ATIVA.
 */
public record SaudeDaFonte(
        FonteDados fonte, StatusDaFonte status, EstatisticasDaFonte estatisticas, Instant proximaColeta) {

    public static SaudeDaFonte de(FonteDados fonte, EstatisticasDaFonte estatisticas, Instant proximaColeta) {
        Objects.requireNonNull(fonte, "fonte");
        EstatisticasDaFonte e = estatisticas == null ? EstatisticasDaFonte.VAZIA : estatisticas;
        StatusDaFonte status;
        if (!fonte.ativa()) {
            status = StatusDaFonte.DESATIVADA;
        } else if (e.ultimaFalhou()) {
            status = StatusDaFonte.COM_FALHA;
        } else {
            status = StatusDaFonte.ATIVA;
        }
        return new SaudeDaFonte(fonte, status, e, fonte.ativa() ? proximaColeta : null);
    }

    /** Falhas sobre coletas terminadas na janela recente, de 0 a 1. Vazio se não houve coleta. */
    public Optional<Double> taxaDeFalha() {
        return estatisticas.recentes() == 0
                ? Optional.empty()
                : Optional.of((double) estatisticas.falhasRecentes() / estatisticas.recentes());
    }
}
