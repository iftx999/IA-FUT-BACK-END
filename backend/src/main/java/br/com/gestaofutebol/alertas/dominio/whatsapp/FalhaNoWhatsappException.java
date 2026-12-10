package br.com.gestaofutebol.alertas.dominio.whatsapp;

/** O provedor recusou ou não respondeu. Só o código vai para registro e log, nunca o número ou o texto. */
public class FalhaNoWhatsappException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String codigo;
    private final boolean definitiva;

    /** @param definitiva tentar de novo não adianta (número sem WhatsApp, modelo recusado) */
    public FalhaNoWhatsappException(String codigo, boolean definitiva) {
        super("falha no WhatsApp: " + codigo);
        this.codigo = codigo;
        this.definitiva = definitiva;
    }

    public String codigo() {
        return codigo;
    }

    public boolean definitiva() {
        return definitiva;
    }
}
