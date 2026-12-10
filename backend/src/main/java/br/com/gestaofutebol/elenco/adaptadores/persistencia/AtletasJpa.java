package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.elenco.dominio.FiltroDeAtletas;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
class AtletasJpa implements Atletas {

    private final AtletaJpaRepository repositorio;

    AtletasJpa(AtletaJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Atleta> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(AtletaEntidade::paraDominio);
    }

    @Override
    public List<Atleta> porIds(UUID clubeId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndIdIn(clubeId, ids).stream()
                .map(AtletaEntidade::paraDominio)
                .toList();
    }

    @Override
    public List<Atleta> buscar(UUID clubeId, FiltroDeAtletas filtro) {
        Specification<AtletaEntidade> spec = (raiz, consulta, cb) ->
                cb.and(cb.equal(raiz.get("clubeId"), clubeId), cb.equal(raiz.get("ativo"), filtro.ativo()));
        if (filtro.posicao().isPresent()) {
            spec = spec.and((raiz, consulta, cb) ->
                    cb.equal(raiz.get("posicao"), filtro.posicao().get()));
        }
        if (filtro.nome().isPresent()) {
            String padrao = "%" + escaparLike(filtro.nome().get()) + "%";
            spec = spec.and((raiz, consulta, cb) -> cb.like(raiz.get("nomeBusca"), padrao, '\\'));
        }
        return repositorio.findAll(spec, Sort.by("nomeBusca", "id")).stream()
                .map(AtletaEntidade::paraDominio)
                .toList();
    }

    @Override
    public Atleta salvar(Atleta atleta) {
        AtletaEntidade entidade = repositorio
                .findByIdAndClubeId(atleta.id(), atleta.clubeId())
                .map(existente -> {
                    existente.copiar(atleta);
                    return existente;
                })
                .orElseGet(() -> AtletaEntidade.de(atleta));
        return repositorio.save(entidade).paraDominio();
    }

    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
