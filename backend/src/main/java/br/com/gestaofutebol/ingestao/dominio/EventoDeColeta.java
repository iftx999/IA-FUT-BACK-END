package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.UUID;

/**
 * Evento publicado na fila ao fim de cada coleta. O id do evento é o id da coleta: republicar a
 * mesma coleta gera o mesmo evento, e os consumidores o reconhecem.
 */
public sealed interface EventoDeColeta permits ColetaConcluida, ColetaFalhou {

    UUID eventoId();

    UUID clubeId();

    UUID coletaId();

    UUID fonteId();

    UUID partidaId();

    /** Minutos antes do jogo (ex.: 1440 = 24 h). */
    long antecedenciaMin();

    Instant ocorridoEm();

    static EventoDeColeta de(ColetaBruta coleta) {
        return switch (coleta.status()) {
            case CONCLUIDA ->
                new ColetaConcluida(
                        coleta.id(),
                        coleta.clubeId(),
                        coleta.id(),
                        coleta.fonteId(),
                        coleta.partidaId(),
                        coleta.antecedencia().toMinutes(),
                        coleta.hashDoConteudo(),
                        coleta.concluidaEm());
            case FALHOU ->
                new ColetaFalhou(
                        coleta.id(),
                        coleta.clubeId(),
                        coleta.id(),
                        coleta.fonteId(),
                        coleta.partidaId(),
                        coleta.antecedencia().toMinutes(),
                        coleta.tentativas(),
                        coleta.erro(),
                        coleta.concluidaEm());
            case EM_ANDAMENTO -> throw new IllegalStateException("coleta ainda em andamento: " + coleta.id());
        };
    }
}
