package br.com.gestaofutebol.disciplina.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Jogo do clube numa competição, visto pela disciplina. Só um jogo encerrado conta como suspensão
 * cumprida; jogo agendado, em andamento ou adiado não.
 */
public record JogoDoClube(UUID partidaId, int rodada, boolean encerrado) {

    public JogoDoClube {
        Objects.requireNonNull(partidaId, "partidaId");
    }
}
