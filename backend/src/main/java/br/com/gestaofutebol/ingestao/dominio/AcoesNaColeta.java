package br.com.gestaofutebol.ingestao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.UUID;

public interface AcoesNaColeta {

    void registrar(UUID clubeId, UUID usuarioId, TipoDeAcao tipo, UUID alvoId, String descricao, Instant agora);

    /** Da mais recente. */
    Pagina<AcaoNaColeta> listar(UUID clubeId, PedidoPagina pedido);
}
