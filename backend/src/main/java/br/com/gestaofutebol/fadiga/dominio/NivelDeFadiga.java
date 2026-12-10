package br.com.gestaofutebol.fadiga.dominio;

/**
 * Nível de fadiga de um atleta. {@code NAO_CALCULADO} quando faltam dados ou não há regra ativa:
 * nunca se chuta um nível. A ordem da declaração é a ordem de gravidade.
 */
public enum NivelDeFadiga {
    NAO_CALCULADO,
    BAIXA,
    MEDIA,
    ALTA;

    /** Só média e alta saem de uma regra; baixa é a ausência de regra disparada. */
    public boolean resultadoDeRegra() {
        return this == MEDIA || this == ALTA;
    }
}
