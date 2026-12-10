package br.com.gestaofutebol.calendario.adaptadores.persistencia;

import br.com.gestaofutebol.calendario.dominio.Rodada;
import br.com.gestaofutebol.calendario.dominio.Rodadas;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class RodadasJpa implements Rodadas {

    private final RodadaJpaRepository repositorio;

    RodadasJpa(RodadaJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Rodada> daCompeticao(UUID clubeId, UUID competicaoId, int numero) {
        return repositorio
                .findByClubeIdAndCompeticaoIdAndNumero(clubeId, competicaoId, numero)
                .map(RodadaEntidade::paraDominio);
    }

    @Override
    public List<Rodada> porIds(UUID clubeId, Collection<UUID> ids) {
        return ids.isEmpty()
                ? List.of()
                : repositorio.findByClubeIdAndIdIn(clubeId, ids).stream()
                        .map(RodadaEntidade::paraDominio)
                        .toList();
    }

    @Override
    public List<Rodada> todasDaCompeticao(UUID clubeId, UUID competicaoId) {
        return repositorio.findByClubeIdAndCompeticaoIdOrderByNumero(clubeId, competicaoId).stream()
                .map(RodadaEntidade::paraDominio)
                .toList();
    }

    @Override
    public Rodada salvar(Rodada rodada) {
        RodadaEntidade entidade = repositorio
                .findByIdAndClubeId(rodada.id(), rodada.clubeId())
                .map(existente -> {
                    existente.copiar(rodada);
                    return existente;
                })
                .orElseGet(() -> RodadaEntidade.de(rodada));
        return repositorio.save(entidade).paraDominio();
    }
}
