package br.com.gestaofutebol.alertas.aplicacao;

import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.RegrasDeAlerta;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras de alerta do clube (destinatários, prioridade, ligada ou não). Só o GESTOR. */
@Service
@PreAuthorize("hasRole('GESTOR')")
public class RegraAlertaServico {

    private final RegrasDeAlerta regras;
    private final ContextoDeClube contexto;

    public RegraAlertaServico(RegrasDeAlerta regras, ContextoDeClube contexto) {
        this.regras = regras;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public List<RegraAlerta> listar() {
        UUID clubeId = contexto.clubeAtual();
        return Arrays.stream(TipoAlerta.values())
                .map(t -> regras.vigente(clubeId, t))
                .toList();
    }

    @Transactional
    public RegraAlerta atualizar(TipoAlerta tipo, Prioridade prioridade, Set<Perfil> destinatarios, boolean ativa) {
        return regras.salvar(new RegraAlerta(contexto.clubeAtual(), tipo, prioridade, destinatarios, ativa));
    }
}
