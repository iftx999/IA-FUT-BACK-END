package br.com.gestaofutebol.verificacao.dominio;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.util.Objects;

/**
 * Regra inicial de confiança (T014), sem verificação cruzada: só fonte marcada como oficial produz fato
 * OFICIAL. Qualquer outra (API esportiva, estatística, imprensa, definida pelo clube) entra como RUMOR
 * até a fase 3 confirmar por várias fontes.
 */
public final class AtribuicaoDeConfianca {

    private AtribuicaoDeConfianca() {}

    public static NivelDeConfianca inicial(TipoDeFonte tipoDaFonte) {
        Objects.requireNonNull(tipoDaFonte, "tipoDaFonte");
        return tipoDaFonte == TipoDeFonte.OFICIAL ? NivelDeConfianca.OFICIAL : NivelDeConfianca.RUMOR;
    }
}
