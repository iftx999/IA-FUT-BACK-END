package br.com.gestaofutebol.importacao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.List;
import java.util.UUID;

public interface ImportacoesDeColeta {

    /** Grava ou substitui o resultado da coleta (a reimportação sobrescreve). */
    void salvar(ResultadoDaImportacao resultado);

    Pagina<ResultadoDaImportacao> listar(UUID clubeId, PedidoPagina pedido);

    /** Coletas da fonte que ficaram com pendências, da mais recente. */
    List<UUID> comPendencias(UUID clubeId, UUID fonteId, int limite);
}
