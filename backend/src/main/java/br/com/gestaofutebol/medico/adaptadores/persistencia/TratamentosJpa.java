package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.medico.dominio.Tratamento;
import br.com.gestaofutebol.medico.dominio.Tratamentos;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class TratamentosJpa implements Tratamentos {

    private final TratamentoJpaRepository repositorio;

    TratamentosJpa(TratamentoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Tratamento> porId(UUID clubeId, UUID id) {
        return repositorio.findByIdAndClubeId(id, clubeId).map(TratamentoEntidade::paraDominio);
    }

    @Override
    public List<Tratamento> dasLesoes(UUID clubeId, Collection<UUID> lesaoIds) {
        if (lesaoIds.isEmpty()) {
            return List.of();
        }
        return repositorio.findByClubeIdAndLesaoIdInOrderByInicioAscCriadoEmAsc(clubeId, lesaoIds).stream()
                .map(TratamentoEntidade::paraDominio)
                .toList();
    }

    @Override
    public Tratamento salvar(Tratamento tratamento) {
        return repositorio.save(TratamentoEntidade.de(tratamento)).paraDominio();
    }
}
