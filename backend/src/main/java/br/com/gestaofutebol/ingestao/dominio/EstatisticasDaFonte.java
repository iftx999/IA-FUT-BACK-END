package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;

/**
 * Números das coletas de uma fonte. "Recentes" são as terminadas desde o início da janela do painel.
 *
 * @param ultimaComSucesso fim da última coleta concluída (nulo se nunca concluiu)
 * @param ultimaTerminada fim da última coleta concluída ou falha (nulo se nenhuma terminou)
 * @param ultimaFalhou a última coleta terminada falhou
 * @param tempoMedioMs duração média das coletas recentes (nulo sem coletas)
 * @param bytesRecentes volume bruto recebido nas coletas recentes
 */
public record EstatisticasDaFonte(
        Instant ultimaComSucesso,
        Instant ultimaTerminada,
        boolean ultimaFalhou,
        String ultimoErro,
        int recentes,
        int falhasRecentes,
        Long tempoMedioMs,
        long bytesRecentes) {

    public static final EstatisticasDaFonte VAZIA = new EstatisticasDaFonte(null, null, false, null, 0, 0, null, 0);
}
