package br.com.gestaofutebol.importacao.adaptadores.web;

import br.com.gestaofutebol.importacao.aplicacao.ClubePelaFonte.CampeonatoVinculado;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record CampeonatoVinculadoResposta(
        String campeonatoId,
        String nome,
        UUID competicaoId,
        UUID fonteId,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Jogo lançado para a primeira coleta")
        UUID partidaInicialId,

        @Schema(
                types = {"string", "null"},
                format = "uuid",
                description = "Primeira coleta, em andamento")
        UUID coletaId,

        @Schema(description = "Competição e fonte criadas agora (falso: já estavam vinculadas)")
        boolean novo,

        @Schema(types = {"string", "null"}) String aviso) {

    static CampeonatoVinculadoResposta de(CampeonatoVinculado c) {
        return new CampeonatoVinculadoResposta(
                c.campeonatoId(),
                c.nome(),
                c.competicaoId(),
                c.fonteId(),
                c.partidaInicialId(),
                c.coletaId(),
                c.novo(),
                c.aviso());
    }
}
