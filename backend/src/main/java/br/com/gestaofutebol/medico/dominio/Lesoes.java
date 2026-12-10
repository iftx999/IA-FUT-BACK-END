package br.com.gestaofutebol.medico.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência das lesões. Sempre restrita ao clube informado (além da RLS). */
public interface Lesoes {

    Optional<Lesao> porId(UUID clubeId, UUID id);

    /** Histórico do atleta, da mais recente. */
    List<Lesao> doAtleta(UUID clubeId, UUID atletaId);

    /** Lesões nas situações pedidas, da mais recente. */
    Pagina<Lesao> nasSituacoes(UUID clubeId, Collection<SituacaoLesao> situacoes, PedidoPagina pedido);

    /** Lesões ainda não liberadas dos atletas informados (para o status, em lote). */
    List<Lesao> abertasDos(UUID clubeId, Collection<UUID> atletaIds);

    /** Todas as lesões em aberto do clube. */
    List<Lesao> abertas(UUID clubeId);

    Lesao salvar(Lesao lesao);
}
