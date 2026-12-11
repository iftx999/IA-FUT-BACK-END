package br.com.gestaofutebol.privacidade.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos pedidos. Sempre restrita ao clube informado (além da RLS). */
public interface PedidosDoTitular {

    void registrar(PedidoDoTitular pedido);

    Optional<PedidoDoTitular> porId(UUID clubeId, UUID id);

    /** Abertos pelo prazo mais próximo; concluídos, do mais recente. */
    Pagina<PedidoDoTitular> listar(UUID clubeId, boolean abertos, PedidoPagina pagina);

    /** Grava a conclusão só se o pedido ainda estiver aberto. Devolve se gravou. */
    boolean concluir(PedidoDoTitular concluido);
}
