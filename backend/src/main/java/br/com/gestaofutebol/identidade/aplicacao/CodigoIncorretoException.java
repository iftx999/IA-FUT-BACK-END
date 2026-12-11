package br.com.gestaofutebol.identidade.aplicacao;

public class CodigoIncorretoException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;
    static final String TEXTO = "Código incorreto ou já usado. Espere o próximo e tente de novo.";

    public CodigoIncorretoException() {
        super(TEXTO);
    }
}
