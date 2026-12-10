package br.com.gestaofutebol.alertas.adaptadores.web;

import br.com.gestaofutebol.alertas.dominio.Prioridade;
import br.com.gestaofutebol.alertas.dominio.RegraAlerta;
import br.com.gestaofutebol.alertas.dominio.TipoAlerta;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import java.util.List;

public record RegraAlertaResposta(
        TipoAlerta tipo, String rotulo, Prioridade prioridade, List<Perfil> destinatarios, boolean ativa) {

    static RegraAlertaResposta de(RegraAlerta r) {
        return new RegraAlertaResposta(
                r.tipo(),
                r.tipo().rotulo(),
                r.prioridade(),
                r.destinatarios().stream().sorted().toList(),
                r.ativa());
    }
}
