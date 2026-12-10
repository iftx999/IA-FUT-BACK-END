package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.DossieGerado;
import java.time.Instant;
import java.util.UUID;

record VersaoDoDossieResposta(UUID id, int versao, Instant geradoEm, UUID adversarioId, String adversarioNome) {

    static VersaoDoDossieResposta de(DossieGerado d) {
        return new VersaoDoDossieResposta(
                d.id(),
                d.versao(),
                d.geradoEm(),
                d.dossie().adversarioId(),
                d.dossie().adversarioNome());
    }
}
