package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Optional;
import java.util.UUID;

/** Dossiês gerados. Nunca se apaga nem altera um dossiê: gerar de novo cria a versão seguinte. */
public interface DossiesDoAdversario {

    /** Grava com a próxima versão da partida (a primeira é 1). */
    DossieGerado gravar(UUID clubeId, DossieDoAdversario dossie, UUID geradoPor);

    Optional<DossieGerado> porId(UUID clubeId, UUID id);

    /** Da versão mais nova para a mais antiga. */
    Pagina<DossieGerado> daPartida(UUID clubeId, UUID partidaId, PedidoPagina pedido);
}
