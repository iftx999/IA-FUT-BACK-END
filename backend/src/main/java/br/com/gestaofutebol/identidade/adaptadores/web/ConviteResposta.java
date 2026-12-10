package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.GestaoDeUsuarios.Convite;
import io.swagger.v3.oas.annotations.media.Schema;

public record ConviteResposta(
        UsuarioDoClubeResposta usuario,

        @Schema(description = "Falso quando nada foi enviado: e-mail recusado pelo servidor ou sem convite a mandar.")
        boolean emailEnviado) {

    static ConviteResposta de(Convite convite) {
        return new ConviteResposta(UsuarioDoClubeResposta.de(convite.usuario()), convite.emailEnviado());
    }
}
