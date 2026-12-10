package br.com.gestaofutebol.ingestao.dominio;

import java.time.Instant;
import java.util.UUID;

/** A fonte respondeu e o dado bruto está gravado (leia com {@code ColetasBrutas.conteudo}). */
public record ColetaConcluida(
        UUID eventoId,
        UUID clubeId,
        UUID coletaId,
        UUID fonteId,
        UUID partidaId,
        long antecedenciaMin,
        String hashDoConteudo,
        Instant ocorridoEm)
        implements EventoDeColeta {}
