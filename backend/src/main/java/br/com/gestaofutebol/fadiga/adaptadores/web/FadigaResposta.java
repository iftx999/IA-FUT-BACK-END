package br.com.gestaofutebol.fadiga.adaptadores.web;

import br.com.gestaofutebol.fadiga.aplicacao.FadigaServico;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Fadiga do elenco ativo numa data.
 *
 * @param regrasSugeridas o clube ainda usa as regras sugeridas, não revisadas pela preparação física
 */
public record FadigaResposta(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate referencia,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean regrasSugeridas,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<FadigaDoAtletaResposta> atletas) {

    /**
     * @param motivos por que o atleta está no nível; nunca vazio
     * @param pendencias dados que faltam (média ou alta podem estar subestimadas)
     */
    public record FadigaDoAtletaResposta(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            UUID atletaId,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            NivelDeFadiga nivel,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            List<String> motivos,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            List<String> pendencias) {}

    static FadigaResposta de(FadigaServico.Avaliacoes a) {
        return new FadigaResposta(
                a.referencia(),
                a.regrasSugeridas(),
                a.atletas().stream()
                        .map(f -> new FadigaDoAtletaResposta(
                                f.atletaId(),
                                f.avaliacao().nivel(),
                                f.avaliacao().motivos(),
                                f.avaliacao().pendencias()))
                        .toList());
    }
}
