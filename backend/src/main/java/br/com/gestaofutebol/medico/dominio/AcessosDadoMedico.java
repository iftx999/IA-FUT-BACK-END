package br.com.gestaofutebol.medico.dominio;

import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Porta da trilha de auditoria do dado clínico. Só grava e lê: nada é alterado nem apagado. */
public interface AcessosDadoMedico {

    void registrar(Collection<AcessoDadoMedico> acessos);

    /** Do mais recente para o mais antigo, opcionalmente de um atleta. */
    Pagina<AcessoDadoMedico> listar(UUID clubeId, Optional<UUID> atletaId, PedidoPagina pedido);
}
