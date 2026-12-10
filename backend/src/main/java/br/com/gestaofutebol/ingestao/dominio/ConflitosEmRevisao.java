package br.com.gestaofutebol.ingestao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ConflitosEmRevisao {

    /**
     * Guarda o conflito para revisão. Ignora o evento repetido e a mesma divergência (partida, dado e
     * valores) que já espera o analista.
     *
     * @return se entrou na fila
     */
    boolean registrar(ConflitoDeFontes conflito);

    /** Pendentes, dos mais antigos. */
    Pagina<ConflitoEmRevisao> pendentes(UUID clubeId, PedidoPagina pedido);

    Optional<ConflitoEmRevisao> porId(UUID clubeId, UUID id);

    void resolver(UUID clubeId, UUID id, String valorEscolhido, UUID usuarioId, Instant agora);
}
