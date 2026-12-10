package br.com.gestaofutebol.verificacao.dominio;

/** Selo que o relatório (T025) mostra ao lado de cada informação. */
public enum SeloDoRelatorio {
    CONFIRMADO_OFICIAL("Confirmado oficial"),
    IMPRENSA("Imprensa"),
    NAO_CONFIRMADO("Não confirmado");

    private final String rotulo;

    SeloDoRelatorio(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }

    /** Fato em conflito, contestado ou substituído nunca sai como confirmado. */
    public static SeloDoRelatorio de(NivelDeConfianca confianca, SituacaoDoFato situacao) {
        if (situacao != SituacaoDoFato.VIGENTE) {
            return NAO_CONFIRMADO;
        }
        return switch (confianca) {
            case OFICIAL -> CONFIRMADO_OFICIAL;
            case CONFIRMADO_POR_VARIAS -> IMPRENSA;
            case RUMOR -> NAO_CONFIRMADO;
        };
    }
}
