package br.com.gestaofutebol.elenco.adaptadores.persistencia;

import br.com.gestaofutebol.elenco.dominio.Contrato;
import br.com.gestaofutebol.elenco.dominio.Contratos;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ContratosJpa implements Contratos {

    private final ContratoJpaRepository repositorio;

    ContratosJpa(ContratoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Contrato> doAtleta(UUID clubeId, UUID atletaId) {
        return repositorio.findByAtletaIdAndClubeId(atletaId, clubeId).map(ContratoEntidade::paraDominio);
    }

    @Override
    public Contrato salvar(Contrato contrato) {
        ContratoEntidade entidade = repositorio
                .findById(contrato.id())
                .map(existente -> {
                    existente.copiar(contrato);
                    return existente;
                })
                .orElseGet(() -> ContratoEntidade.de(contrato));
        return repositorio.save(entidade).paraDominio();
    }
}
