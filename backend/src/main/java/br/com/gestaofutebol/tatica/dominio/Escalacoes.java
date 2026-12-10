package br.com.gestaofutebol.tatica.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Escalacoes {

    /** A versão usada no jogo (a principal). É a que os outros módulos leem. */
    Optional<Escalacao> daPartida(UUID clubeId, UUID partidaId);

    /** Todas as versões salvas da partida, da A para a B. */
    List<Escalacao> versoes(UUID clubeId, UUID partidaId);

    /** Escalação do jogo (principal) salva da partida mais recente anterior à informada (pela data do jogo). */
    Optional<Escalacao> anteriorA(UUID clubeId, UUID partidaId);

    Escalacao salvar(Escalacao escalacao);

    /** Troca a versão usada no jogo. A versão precisa estar salva. */
    void definirPrincipal(UUID clubeId, UUID partidaId, Versao versao);
}
