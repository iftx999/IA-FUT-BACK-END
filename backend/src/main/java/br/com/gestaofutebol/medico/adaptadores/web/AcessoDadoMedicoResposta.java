package br.com.gestaofutebol.medico.adaptadores.web;

import br.com.gestaofutebol.medico.aplicacao.AcessoDetalhado;
import java.time.Instant;
import java.util.UUID;

public record AcessoDadoMedicoResposta(
        UUID id, UUID usuarioId, String usuarioNome, UUID atletaId, String atletaNome, Instant acessadoEm) {

    static AcessoDadoMedicoResposta de(AcessoDetalhado d) {
        var a = d.acesso();
        return new AcessoDadoMedicoResposta(
                a.id(), a.usuarioId(), d.usuarioNome(), a.atletaId(), d.atletaNome(), a.acessadoEm());
    }
}
