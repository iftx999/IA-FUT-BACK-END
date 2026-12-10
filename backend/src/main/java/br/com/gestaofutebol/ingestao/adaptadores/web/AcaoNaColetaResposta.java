package br.com.gestaofutebol.ingestao.adaptadores.web;

import br.com.gestaofutebol.ingestao.dominio.AcaoNaColeta;
import br.com.gestaofutebol.ingestao.dominio.TipoDeAcao;
import java.time.Instant;
import java.util.UUID;

public record AcaoNaColetaResposta(
        UUID id, UUID usuarioId, String usuario, TipoDeAcao tipo, UUID alvoId, String descricao, Instant feitaEm) {

    static AcaoNaColetaResposta de(AcaoNaColeta a) {
        return new AcaoNaColetaResposta(
                a.id(), a.usuarioId(), a.usuario(), a.tipo(), a.alvoId(), a.descricao(), a.feitaEm());
    }
}
