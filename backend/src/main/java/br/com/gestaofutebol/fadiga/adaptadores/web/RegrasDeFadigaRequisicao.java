package br.com.gestaofutebol.fadiga.adaptadores.web;

import br.com.gestaofutebol.fadiga.dominio.ConfiguracaoDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.RegraDeFadiga;
import br.com.gestaofutebol.fadiga.dominio.TipoDeRegra;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** Substitui todas as regras de fadiga do clube, na ordem enviada. */
public record RegrasDeFadigaRequisicao(
        @NotNull @Size(max = ConfiguracaoDeFadiga.MAXIMO_DE_REGRAS)
        List<@Valid @NotNull RegraDeFadigaRequisicao> regras) {

    public record RegraDeFadigaRequisicao(
            @NotNull TipoDeRegra tipo,

            @Schema(description = "Dias até a data avaliada; nulo na regra de intervalo")
            Integer janelaDias,

            @Schema(description = "Obrigatório se a regra estiver ativa")
            BigDecimal limite,

            @NotNull @Schema(allowableValues = {"MEDIA", "ALTA"})
            NivelDeFadiga nivel,

            @NotNull Boolean ativa) {}

    List<RegraDeFadiga> paraDominio() {
        return regras.stream()
                .map(r -> new RegraDeFadiga(r.tipo(), r.janelaDias(), r.limite(), r.nivel(), r.ativa()))
                .toList();
    }
}
