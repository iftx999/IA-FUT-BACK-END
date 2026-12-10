package br.com.gestaofutebol.disciplina.adaptadores.persistencia;

import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.Cartoes;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class CartoesJpa implements Cartoes {

    private final CartaoJpaRepository repositorio;

    CartoesJpa(CartaoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Cartao> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(CartaoEntidade::paraDominio);
    }

    @Override
    public List<Cartao> daPartida(UUID clubeId, UUID partidaId) {
        return repositorio.daPartida(clubeId, partidaId).stream()
                .map(CartaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Cartao> dasCompeticoes(UUID clubeId, Collection<UUID> competicaoIds) {
        if (competicaoIds.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndCompeticaoIdIn(clubeId, competicaoIds).stream()
                .map(CartaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Cartao> doAtleta(UUID clubeId, UUID atletaId) {
        return repositorio.findByClubeIdAndAtletaIdOrderByCriadoEmDesc(clubeId, atletaId).stream()
                .map(CartaoEntidade::paraDominio)
                .toList();
    }

    @Override
    public Cartao salvar(Cartao cartao) {
        return repositorio.save(CartaoEntidade.de(cartao)).paraDominio();
    }

    @Override
    public void remover(Cartao cartao) {
        repositorio.findByIdAndClubeId(cartao.id(), cartao.clubeId()).ifPresent(repositorio::delete);
    }
}
