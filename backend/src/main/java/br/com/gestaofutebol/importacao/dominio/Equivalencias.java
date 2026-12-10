package br.com.gestaofutebol.importacao.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Equivalencias {

    Optional<Equivalencia> porChave(UUID clubeId, UUID fonteId, TipoDeEntidade tipo, String idExterno);

    Optional<Equivalencia> porId(UUID clubeId, UUID id);

    /** Insere ou atualiza (pela chave fonte, tipo e id externo). */
    Equivalencia salvar(Equivalencia equivalencia);

    /** Fila de revisão: pendentes do clube, das mais antigas. */
    Pagina<Equivalencia> pendentes(UUID clubeId, PedidoPagina pedido);

    long contarPendentes(UUID clubeId);

    /** Ligadas da fonte, de um tipo (ex.: a equipe e as competições vinculadas pelo gestor, T035). */
    List<Equivalencia> ligadas(UUID clubeId, UUID fonteId, TipoDeEntidade tipo);
}
