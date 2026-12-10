package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.AcessoAoRelatorio;
import br.com.gestaofutebol.identidade.dominio.Perfil;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Quem lê o relatório do adversário no clube (T028). */
record AcessoAoRelatorioResposta(
        @Schema(description = "Leem sempre: gestor, comissão técnica e analista")
        List<Perfil> sempre,

        @Schema(description = "Perfis que o gestor pode liberar")
        List<Perfil> liberaveis,

        @Schema(description = "Perfis liberados pelo clube") List<Perfil> perfisLiberados) {

    static AcessoAoRelatorioResposta de(AcessoAoRelatorio a) {
        return new AcessoAoRelatorioResposta(
                List.copyOf(AcessoAoRelatorio.SEMPRE),
                List.copyOf(AcessoAoRelatorio.LIBERAVEIS),
                a.perfisLiberados().stream().sorted().toList());
    }
}
