package br.com.gestaofutebol.alertas.adaptadores.persistencia;

import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.RegrasDeAlerta;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

interface RegraAlertaJpaRepository extends JpaRepository<RegraAlertaEntidade, RegraAlertaEntidade.Chave> {}

@Repository
class RegrasDeAlertaJpa implements RegrasDeAlerta {

    private final RegraAlertaJpaRepository repositorio;

    RegrasDeAlertaJpa(RegraAlertaJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<RegraAlerta> gravada(UUID clubeId, TipoAlerta tipo) {
        return repositorio
                .findById(new RegraAlertaEntidade.Chave(clubeId, tipo))
                .map(RegraAlertaEntidade::paraDominio);
    }

    @Override
    public RegraAlerta salvar(RegraAlerta regra) {
        return repositorio.save(RegraAlertaEntidade.de(regra)).paraDominio();
    }
}
