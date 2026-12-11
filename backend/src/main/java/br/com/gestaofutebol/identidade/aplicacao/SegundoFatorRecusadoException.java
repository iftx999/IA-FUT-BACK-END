package br.com.gestaofutebol.identidade.aplicacao;

/** Senha certa, mas falta o código ou ele não confere (HTTP 401). A tela usa o motivo para pedir o código. */
public class SegundoFatorRecusadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public enum Motivo {
        EXIGIDO,
        INCORRETO
    }

    private final Motivo motivo;

    public SegundoFatorRecusadoException(Motivo motivo) {
        super(
                motivo == Motivo.EXIGIDO
                        ? "Informe o código da verificação em duas etapas."
                        : CodigoIncorretoException.TEXTO);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
