package br.com.gestaofutebol.verificacao.dominio;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Fato de um assunto com o estado gravado, para a verificação cruzada comparar e regravar. */
public record FatoParaVerificar(
        Afirmacao afirmacao,
        String fonte,
        Map<String, String> valor,
        NivelDeConfianca confianca,
        SituacaoDoFato situacao,
        UUID substituidoPor,
        int fontesIndependentes,
        BigDecimal pesoRegistrado) {

    public UUID id() {
        return afirmacao.fatoId();
    }
}
