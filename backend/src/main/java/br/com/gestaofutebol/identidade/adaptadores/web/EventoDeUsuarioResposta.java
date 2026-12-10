package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.GestaoDeUsuarios.ItemDoHistorico;
import br.com.gestaofutebol.identidade.dominio.EventoDeUsuario;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record EventoDeUsuarioResposta(
        UUID id,
        EventoDeUsuario.Tipo tipo,

        @Schema(nullable = true, description = "Nulo quando foi a própria pessoa pelo link, ou a plataforma.")
        String autor,

        @Schema(nullable = true) Perfil perfilAntes,
        @Schema(nullable = true) Perfil perfilDepois,
        Instant ocorridoEm) {

    static EventoDeUsuarioResposta de(ItemDoHistorico item) {
        EventoDeUsuario e = item.evento();
        return new EventoDeUsuarioResposta(
                e.id(), e.tipo(), item.autor(), e.perfilAntes(), e.perfilDepois(), e.ocorridoEm());
    }
}
