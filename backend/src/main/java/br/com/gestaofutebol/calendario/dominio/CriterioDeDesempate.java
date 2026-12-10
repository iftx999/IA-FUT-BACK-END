package br.com.gestaofutebol.calendario.dominio;

/**
 * Critérios de desempate da classificação, aplicados em ordem depois dos pontos. A ordem de cada
 * competição é configurável (regulamento); nenhum critério tem posição fixa no código.
 */
public enum CriterioDeDesempate {
    VITORIAS("Vitórias"),
    SALDO_DE_GOLS("Saldo de gols"),
    GOLS_PRO("Gols pró"),
    /** Pontos nos jogos entre os times empatados (vale para 2 ou mais times). */
    CONFRONTO_DIRETO("Confronto direto"),
    MENOS_GOLS_CONTRA("Menos gols sofridos"),
    VITORIAS_COMO_VISITANTE("Vitórias como visitante"),
    GOLS_PRO_COMO_VISITANTE("Gols pró como visitante");

    private final String rotulo;

    CriterioDeDesempate(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
