package br.com.gestaofutebol.tatica.adaptadores.web;

import br.com.gestaofutebol.tatica.aplicacao.EscalacoesDaPartida;
import br.com.gestaofutebol.tatica.dominio.Limites;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record EscalacaoDaPartidaResposta(
        @Schema(
                types = {"object", "null"},
                implementation = EscalacaoResposta.class,
                description = "A versão usada no jogo; nula enquanto a escalação não foi salva")
        EscalacaoResposta atual,

        @Schema(description = "As versões salvas, da A para a B")
        List<EscalacaoResposta> versoes,

        @Schema(
                types = {"object", "null"},
                implementation = EscalacaoResposta.class,
                description = "Escalação da partida anterior do clube; nula se não houver")
        EscalacaoResposta anterior,

        @Schema(description = "Limite de reservas configurado")
        int maximoReservas,

        @Schema(description = "Limite de setas configurado") int maximoSetas) {

    static EscalacaoDaPartidaResposta de(EscalacoesDaPartida e, Limites limites) {
        return new EscalacaoDaPartidaResposta(
                e.atual().map(EscalacaoResposta::de).orElse(null),
                e.versoes().stream().map(EscalacaoResposta::de).toList(),
                e.anterior().map(EscalacaoResposta::de).orElse(null),
                limites.reservas(),
                limites.setas());
    }
}
