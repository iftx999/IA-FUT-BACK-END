package br.com.gestaofutebol.medico.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.medico.dominio.AcessoDadoMedico;
import br.com.gestaofutebol.medico.dominio.AcessosDadoMedico;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class AcessosDadoMedicoJpa implements AcessosDadoMedico {

    private final AcessoDadoMedicoJpaRepository repositorio;

    AcessosDadoMedicoJpa(AcessoDadoMedicoJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public void registrar(Collection<AcessoDadoMedico> acessos) {
        repositorio.saveAll(acessos.stream().map(AcessoDadoMedicoEntidade::de).toList());
    }

    @Override
    public Pagina<AcessoDadoMedico> listar(UUID clubeId, Optional<UUID> atletaId, PedidoPagina pedido) {
        PageRequest pagina = PageRequest.of(
                pedido.pagina(), pedido.tamanho(), Sort.by(Sort.Order.desc("acessadoEm"), Sort.Order.asc("id")));
        Page<AcessoDadoMedicoEntidade> resultado = atletaId.map(
                        id -> repositorio.findByClubeIdAndAtletaId(clubeId, id, pagina))
                .orElseGet(() -> repositorio.findByClubeId(clubeId, pagina));
        return new Pagina<>(
                resultado.map(AcessoDadoMedicoEntidade::paraDominio).getContent(),
                pedido.pagina(),
                pedido.tamanho(),
                resultado.getTotalElements());
    }
}
