package br.com.gestaofutebol.fadiga.adaptadores.web;

import br.com.gestaofutebol.fadiga.aplicacao.FadigaServico;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegraDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.TipoDeRegra;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Regras de fadiga vigentes no clube.
 *
 * @param sugeridas o clube ainda não salvou regras próprias: valem as sugeridas, a validar com a
 *     preparação física
 * @param sugestao a sugestão do sistema, para restaurar na tela
 */
public record RegrasDeFadigaResposta(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<RegraDeFadigaResposta> regras,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean sugeridas,

        @Schema(
                types = {"string", "null"},
                format = "date-time")
        Instant atualizadaEm,

        @Schema(types = {"string", "null"}) String atualizadaPor,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<RegraDeFadigaResposta> sugestao) {

    public record RegraDeFadigaResposta(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            TipoDeRegra tipo,

            @Schema(
                    types = {"integer", "null"},
                    description = "Nulo na regra de intervalo")
            Integer janelaDias,

            @Schema(
                    types = {"number", "null"},
                    description = "Nulo em regra inativa sem limite")
            BigDecimal limite,

            @Schema(
                    requiredMode = Schema.RequiredMode.REQUIRED,
                    allowableValues = {"MEDIA", "ALTA"})
            NivelDeFadiga nivel,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            boolean ativa) {

        static RegraDeFadigaResposta de(RegraDeFadiga r) {
            return new RegraDeFadigaResposta(r.tipo(), r.janelaDias(), r.limite(), r.nivel(), r.ativa());
        }
    }

    static RegrasDeFadigaResposta de(FadigaServico.Regras r) {
        return new RegrasDeFadigaResposta(
                r.configuracao().regras().stream()
                        .map(RegraDeFadigaResposta::de)
                        .toList(),
                r.configuracao().sugerida(),
                r.configuracao().atualizadaEm(),
                r.atualizadaPorNome(),
                r.sugestao().stream().map(RegraDeFadigaResposta::de).toList());
    }
}
