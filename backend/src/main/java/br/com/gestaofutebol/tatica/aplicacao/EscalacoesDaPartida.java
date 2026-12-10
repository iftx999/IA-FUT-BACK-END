package br.com.gestaofutebol.tatica.aplicacao;

import java.util.List;
import java.util.Optional;

/** As versões salvas da partida e a escalação do jogo anterior, para comparar. */
public record EscalacoesDaPartida(List<EscalacaoDetalhada> versoes, Optional<EscalacaoDetalhada> anterior) {

    /** A versão usada no jogo, se já houver escalação salva. */
    public Optional<EscalacaoDetalhada> atual() {
        return versoes.stream().filter(v -> v.escalacao().principal()).findFirst();
    }
}
