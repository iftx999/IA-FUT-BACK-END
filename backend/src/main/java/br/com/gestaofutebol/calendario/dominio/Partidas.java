package br.com.gestaofutebol.calendario.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Partidas {

    Optional<Partida> porId(UUID clubeId, UUID id);

    List<Partida> porIds(UUID clubeId, Collection<UUID> ids);

    Pagina<Partida> buscar(UUID clubeId, FiltroDePartidas filtro, PedidoPagina pedido);

    /** Partidas do time nas competições informadas, em ordem de data (para a disciplina). */
    List<Partida> doTime(UUID clubeId, UUID timeId, Collection<UUID> competicaoIds);

    /** Todas as partidas da competição (qualquer situação), em ordem de data. */
    List<Partida> daCompeticao(UUID clubeId, UUID competicaoId);

    Partida salvar(Partida partida);
}
