package br.com.gestaofutebol.medico.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.dominio.Pagina;
import br.com.gestaofutebol.compartilhado.dominio.PedidoPagina;
import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Atletas;
import br.com.gestaofutebol.identidade.aplicacao.ConsultaUsuarios;
import br.com.gestaofutebol.medico.dominio.AcessoDadoMedico;
import br.com.gestaofutebol.medico.dominio.AcessosDadoMedico;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta da trilha de acesso ao dado clínico: MEDICO (responsável pelo dado) e GESTOR (responsável
 * pelo clube). A trilha não tem conteúdo clínico, só quem leu, de qual atleta e quando (ADR 0006).
 */
@Service
@PreAuthorize("hasAnyRole('MEDICO', 'GESTOR')")
public class AuditoriaMedicaServico {

    private final AcessosDadoMedico acessos;
    private final Atletas atletas;
    private final ConsultaUsuarios usuarios;
    private final ContextoDeClube contexto;

    public AuditoriaMedicaServico(
            AcessosDadoMedico acessos, Atletas atletas, ConsultaUsuarios usuarios, ContextoDeClube contexto) {
        this.acessos = acessos;
        this.atletas = atletas;
        this.usuarios = usuarios;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public Pagina<AcessoDetalhado> listar(Optional<UUID> atletaId, PedidoPagina pedido) {
        UUID clubeId = contexto.clubeAtual();
        Pagina<AcessoDadoMedico> pagina = acessos.listar(clubeId, atletaId, pedido);
        Map<UUID, String> nomesDeUsuario = usuarios.nomes(
                pagina.itens().stream().map(AcessoDadoMedico::usuarioId).collect(Collectors.toSet()));
        Map<UUID, String> nomesDeAtleta = atletas
                .porIds(
                        clubeId,
                        pagina.itens().stream().map(AcessoDadoMedico::atletaId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(Atleta::id, Atleta::nome));
        return pagina.map(a -> new AcessoDetalhado(
                a, nomesDeUsuario.getOrDefault(a.usuarioId(), "—"), nomesDeAtleta.getOrDefault(a.atletaId(), "—")));
    }
}
