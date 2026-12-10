package br.com.gestaofutebol.disciplina.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Cartão recebido por um atleta do clube numa partida. Dois amarelos na mesma partida são lançados
 * como dois cartões AMARELO; a expulsão é deduzida pela {@link CalculadoraDisciplinar}.
 *
 * @param minuto opcional (nulo quando não se sabe o minuto)
 */
public record Cartao(
        UUID id,
        UUID clubeId,
        UUID partidaId,
        UUID competicaoId,
        UUID atletaId,
        TipoCartao tipo,
        Integer minuto,
        Instant registradoEm) {

    public static final int MINUTO_MAXIMO = 150;

    public Cartao {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(partidaId, "partidaId");
        Objects.requireNonNull(competicaoId, "competicaoId");
        Objects.requireNonNull(atletaId, "atletaId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(registradoEm, "registradoEm");
        if (minuto != null && (minuto < 0 || minuto > MINUTO_MAXIMO)) {
            throw new IllegalArgumentException("minuto deve estar entre 0 e " + MINUTO_MAXIMO);
        }
    }

    public boolean amarelo() {
        return tipo == TipoCartao.AMARELO;
    }
}
