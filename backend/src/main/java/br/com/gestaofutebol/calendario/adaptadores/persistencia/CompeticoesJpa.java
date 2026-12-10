package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.Competicao;
import br.com.gestaofutebol.calendario.dominio.Competicoes;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class CompeticoesJpa implements Competicoes {

    private final CompeticaoJpaRepository repositorio;

    CompeticoesJpa(CompeticaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Competicao> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(CompeticaoEntidade::paraDominio);
    }

    @Override
    public List<Competicao> porIds(UUID clubeId, Collection<UUID> ids) {
        return ids.isEmpty()
                ? List.of()
                : repositorio.findByClubeIdAndIdIn(clubeId, ids).stream()
                        .map(CompeticaoEntidade::paraDominio)
                        .toList();
    }

    @Override
    public List<Competicao> doClube(UUID clubeId) {
        return repositorio.findByClubeIdOrderByTemporadaDescNomeBuscaAsc(clubeId).stream()
                .map(CompeticaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public boolean existeOutraComNome(UUID clubeId, String nomeBusca, int temporada, UUID ignorarId) {
        return repositorio.existsByClubeIdAndNomeBuscaAndTemporadaAndIdNot(clubeId, nomeBusca, temporada, ignorarId);
    }

    @Override
    public Competicao salvar(Competicao competicao) {
        CompeticaoEntidade entidade = repositorio
                .findByIdAndClubeId(competicao.id(), competicao.clubeId())
                .map(existente -> {
                    existente.copiar(competicao);
                    return existente;
                })
                .orElseGet(() -> CompeticaoEntidade.de(competicao));
        return repositorio.save(entidade).paraDominio();
    }
}
