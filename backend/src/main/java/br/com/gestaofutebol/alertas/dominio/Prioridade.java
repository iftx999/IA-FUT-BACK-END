package br.com.gestaofutebol.alertas.dominio;

public enum Prioridade {
    CRITICO,
    ATENCAO,
    INFORMATIVO;

    /** Só alertas críticos furam o horário silencioso. */
    public boolean ignoraSilencio() {
        return this == CRITICO;
    }
}
