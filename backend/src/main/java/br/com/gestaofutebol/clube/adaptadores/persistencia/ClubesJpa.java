package br.com.gestaofutebol.clube.adaptadores.persistencia;

import br.com.gestaofutebol.clube.dominio.Clube;
import br.com.gestaofutebol.clube.dominio.Clubes;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ClubesJpa implements Clubes {

    private final ClubeJpaRepository repositorio;

    ClubesJpa(ClubeJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Clube> porId(UUID id) {
        return repositorio.findById(id).map(ClubeEntidade::paraDominio);
    }

    @Override
    public Clube salvar(Clube clube) {
        ClubeEntidade entidade = repositorio
                .findById(clube.id())
                .map(existente -> {
                    existente.copiar(clube);
                    return existente;
                })
                .orElseGet(() -> ClubeEntidade.de(clube));
        return repositorio.save(entidade).paraDominio();
    }
}
