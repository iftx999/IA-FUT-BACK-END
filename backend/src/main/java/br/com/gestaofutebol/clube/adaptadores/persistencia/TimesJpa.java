package br.com.gestaofutebol.clube.adaptadores.persistencia;

import br.com.gestaofutebol.clube.dominio.Time;
import br.com.gestaofutebol.clube.dominio.Times;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
class TimesJpa implements Times {

    private final TimeJpaRepository repositorio;

    TimesJpa(TimeJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<Time> porId(UUID id) {
        return repositorio.findById(id).map(TimeEntidade::paraDominio);
    }

    @Override
    public List<Time> porIds(Collection<UUID> ids) {
        return ids.isEmpty()
                ? List.of()
                : repositorio.findAllById(ids).stream()
                        .map(TimeEntidade::paraDominio)
                        .toList();
    }

    @Override
    public Pagina<Time> buscar(String trechoNormalizado, PedidoPagina pedido) {
        String padrao = "%"
                + trechoNormalizado.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Page<TimeEntidade> pagina = repositorio.buscar(padrao, PageRequest.of(pedido.pagina(), pedido.tamanho()));
        return new Pagina<>(
                pagina.map(TimeEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                pagina.getTotalElements());
    }

    @Override
    public boolean existeComNome(String nomeBusca) {
        return repositorio.existsByNomeBusca(nomeBusca);
    }

    @Override
    public Time salvar(Time time) {
        TimeEntidade entidade = repositorio
                .findById(time.id())
                .map(existente -> {
                    existente.copiar(time);
                    return existente;
                })
                .orElseGet(() -> TimeEntidade.de(time));
        return repositorio.save(entidade).paraDominio();
    }
}
