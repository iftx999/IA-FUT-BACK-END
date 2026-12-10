package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.medico.dominio.Lesao;
import br.com.gestaofutebol.medico.dominio.Lesoes;
import br.com.gestaofutebol.medico.dominio.SituacaoLesao;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class LesoesJpa implements Lesoes {

    private final LesaoJpaRepository repositorio;

    LesoesJpa(LesaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Lesao> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(LesaoEntidade::paraDominio);
    }

    @Override
    public List<Lesao> doAtleta(UUID clubeId, UUID atletaId) {
        return repositorio.findByClubeIdAndAtletaIdOrderByDataDescCriadoEmDesc(clubeId, atletaId).stream()
                .map(LesaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public Pagina<Lesao> nasSituacoes(UUID clubeId, Collection<SituacaoLesao> situacoes, PedidoPagina pedido) {
        Page<LesaoEntidade> pagina = repositorio.findByClubeIdAndSituacaoIn(
                clubeId,
                situacoes,
                PageRequest.of(
                        pedido.pagina(), pedido.tamanho(), Sort.by(Sort.Order.desc("data"), Sort.Order.asc("id"))));
        return new Pagina<>(
                pagina.map(LesaoEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public List<Lesao> abertasDos(UUID clubeId, Collection<UUID> atletaIds) {
        if (atletaIds.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndAtletaIdInAndSituacaoNot(clubeId, atletaIds, SituacaoLesao.LIBERADA).stream()
                .map(LesaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Lesao> abertas(UUID clubeId) {
        return repositorio.findByClubeIdAndSituacaoNot(clubeId, SituacaoLesao.LIBERADA).stream()
                .map(LesaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public Lesao salvar(Lesao lesao) {
        return repositorio.save(LesaoEntidade.de(lesao)).paraDominio();
    }
}
