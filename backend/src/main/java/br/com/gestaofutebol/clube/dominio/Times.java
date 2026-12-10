package br.com.gestaofutebol.clube.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de times (globais). */
public interface Times {

    Optional<Time> porId(UUID id);

    /** Times dos ids pedidos (ids inexistentes são ignorados). Uma consulta, sem N+1. */
    List<Time> porIds(Collection<UUID> ids);

    /** Busca pelo nome normalizado, em ordem alfabética. Trecho vazio lista todos. */
    Pagina<Time> buscar(String trechoNormalizado, PedidoPagina pedido);

    boolean existeComNome(String nomeBusca);

    Time salvar(Time time);
}
