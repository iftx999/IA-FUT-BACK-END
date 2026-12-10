package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.FiltroDePartidas;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.Partidas;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
class PartidasJpa implements Partidas {

    private final PartidaJpaRepository repositorio;

    PartidasJpa(PartidaJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Partida> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(PartidaEntidade::paraDominio);
    }

    @Override
    public Pagina<Partida> buscar(UUID clubeId, FiltroDePartidas filtro, PedidoPagina pedido) {
        Specification<PartidaEntidade> spec = (raiz, consulta, cb) -> cb.equal(raiz.get("clubeId"), clubeId);
        if (filtro.competicaoId().isPresent()) {
            UUID competicao = filtro.competicaoId().get();
            spec = spec.and((raiz, consulta, cb) -> cb.equal(raiz.get("competicaoId"), competicao));
        }
        if (filtro.timeId().isPresent()) {
            UUID time = filtro.timeId().get();
            spec = spec.and((raiz, consulta, cb) ->
                    cb.or(cb.equal(raiz.get("mandanteId"), time), cb.equal(raiz.get("visitanteId"), time)));
        }
        Sort ordem = Sort.by("dataHora", "id");
        switch (filtro.periodo()) {
            case PROXIMAS ->
                spec = spec.and((raiz, consulta, cb) -> cb.notEqual(raiz.get("situacao"), SituacaoPartida.ENCERRADA));
            case PASSADAS -> {
                spec = spec.and((raiz, consulta, cb) -> cb.equal(raiz.get("situacao"), SituacaoPartida.ENCERRADA));
                ordem = Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"));
            }
            case TODAS -> {
                // sem filtro de situação
            }
        }
        Page<PartidaEntidade> pagina =
                repositorio.findAll(spec, PageRequest.of(pedido.pagina(), pedido.tamanho(), ordem));
        return new Pagina<>(
                pagina.map(PartidaEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public List<Partida> porIds(UUID clubeId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndIdIn(clubeId, ids).stream()
                .map(PartidaEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Partida> doTime(UUID clubeId, UUID timeId, Collection<UUID> competicaoIds) {
        if (competicaoIds.isEmpty()) {
            return List.of();
        }
        Specification<PartidaEntidade> spec = (raiz, consulta, cb) -> cb.and(
                cb.equal(raiz.get("clubeId"), clubeId),
                raiz.get("competicaoId").in(competicaoIds),
                cb.or(cb.equal(raiz.get("mandanteId"), timeId), cb.equal(raiz.get("visitanteId"), timeId)));
        return repositorio.findAll(spec, Sort.by("dataHora", "id")).stream()
                .map(PartidaEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Partida> daCompeticao(UUID clubeId, UUID competicaoId) {
        Specification<PartidaEntidade> spec = (raiz, consulta, cb) ->
                cb.and(cb.equal(raiz.get("clubeId"), clubeId), cb.equal(raiz.get("competicaoId"), competicaoId));
        return repositorio.findAll(spec, Sort.by("dataHora", "id")).stream()
                .map(PartidaEntidade::paraDominio)
                .toList();
    }

    @Override
    public Partida salvar(Partida partida) {
        PartidaEntidade entidade = repositorio
                .findByIdAndClubeId(partida.id(), partida.clubeId())
                .map(existente -> {
                    existente.copiar(partida);
                    return existente;
                })
                .orElseGet(() -> PartidaEntidade.de(partida));
        return repositorio.save(entidade).paraDominio();
    }
}
