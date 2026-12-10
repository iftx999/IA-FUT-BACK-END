package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.UUID;

/** O conector falhou em todas as tentativas. Vai para a fila de falhas (alerta de coleta, T018). */
public record ColetaFalhou(
        UUID eventoId,
        UUID clubeId,
        UUID coletaId,
        UUID fonteId,
        UUID partidaId,
        long antecedenciaMin,
        int tentativas,
        String erro,
        Instant ocorridoEm)
        implements EventoDeColeta {}
