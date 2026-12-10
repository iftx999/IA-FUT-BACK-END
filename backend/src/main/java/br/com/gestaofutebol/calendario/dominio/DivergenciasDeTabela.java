package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface DivergenciasDeTabela {

    Optional<DivergenciaDeTabela> aberta(UUID clubeId, UUID competicaoId, UUID fonteId);

    void salvar(DivergenciaDeTabela divergencia);

    void superar(UUID clubeId, UUID id, Instant quando);

    /** Abertas, da mais recente. */
    Pagina<DivergenciaDeTabela> abertas(UUID clubeId, PedidoPagina pedido);
}
