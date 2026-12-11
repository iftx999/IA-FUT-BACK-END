package br.com.gestaofutebol.identidade.adaptadores.web;

import br.com.gestaofutebol.identidade.aplicacao.GestaoDeUsuarios.UsuarioDoClube;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import br.com.gestaofutebol.identidade.dominio.SituacaoDoUsuario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record UsuarioDoClubeResposta(
        UUID id,
        String nome,
        String email,
        Perfil perfil,
        SituacaoDoUsuario situacao,

        @Schema(nullable = true, description = "Validade do convite, só para quem ainda não definiu a senha.")
        Instant conviteVenceEm,

        @Schema(description = "Se a pessoa ativou a verificação em duas etapas.")
        boolean duasEtapas) {

    static UsuarioDoClubeResposta de(UsuarioDoClube item) {
        var u = item.usuario();
        return new UsuarioDoClubeResposta(
                u.id(), u.nome(), u.email(), u.perfil(), u.situacao(), item.conviteVenceEm(), item.duasEtapas());
    }
}
