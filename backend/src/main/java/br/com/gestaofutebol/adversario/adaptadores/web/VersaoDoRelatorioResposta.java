package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.RelatorioGerado;
import java.time.Instant;
import java.util.UUID;

record VersaoDoRelatorioResposta(
        UUID id, int versao, Instant geradoEm, UUID dossieId, int dossieVersao, String adversarioNome) {

    static VersaoDoRelatorioResposta de(RelatorioGerado g) {
        var r = g.relatorio();
        return new VersaoDoRelatorioResposta(
                g.id(), g.versao(), g.geradoEm(), r.dossieId(), r.dossieVersao(), r.adversarioNome());
    }
}
