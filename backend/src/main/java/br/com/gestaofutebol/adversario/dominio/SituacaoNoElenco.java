package br.com.gestaofutebol.adversario.dominio;

/**
 * Situação de um atleta do próprio clube que interessa ao relatório. Só o status: o detalhe clínico
 * nunca chega a este módulo (ADR 0006).
 */
public enum SituacaoNoElenco {
    LESIONADO("está lesionado"),
    EM_RETORNO("está em retorno de lesão"),
    SUSPENSO("está suspenso"),
    PENDURADO("está pendurado: mais um amarelo e cumpre suspensão");

    private final String frase;

    SituacaoNoElenco(String frase) {
        this.frase = frase;
    }

    public String frase() {
        return frase;
    }
}
