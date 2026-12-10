package br.com.gestaofutebol.adversario.dominio;

/** O que um item do cruzamento com o seu elenco representa para o seu time (T030). */
public enum TipoDeItem {
    RISCO("Risco"),
    ATENCAO("Ponto de atenção"),
    VANTAGEM("Vantagem");

    private final String rotulo;

    TipoDeItem(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
