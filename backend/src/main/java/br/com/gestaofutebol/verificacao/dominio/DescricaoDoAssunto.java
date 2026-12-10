package br.com.gestaofutebol.verificacao.dominio;

import java.util.Map;

/**
 * Textos do alerta de conflito. Sem trecho de matéria e sem motivo de indisponibilidade (lesão ou
 * suspensão): só o dado em disputa e o que cada fonte diz.
 */
public final class DescricaoDoAssunto {

    private DescricaoDoAssunto() {}

    public static String dado(String assunto, Map<String, String> valor) {
        String atleta = valor.getOrDefault("atleta", "atleta");
        return switch (NaturezaDoAssunto.de(assunto)) {
            case UNICO ->
                assunto.startsWith("partida:")
                        ? "placar de " + valor.getOrDefault("mandante", "?") + " x "
                                + valor.getOrDefault("visitante", "?")
                        : "cartão de " + atleta;
            case DISPONIBILIDADE -> "situação de " + atleta;
            case LIVRE ->
                (assunto.startsWith("escalacao:") ? "provável escalação" : "esquema tático")
                        + (valor.get("time") == null ? "" : " de " + valor.get("time"));
        };
    }

    public static String sentido(String assunto, String sentido) {
        return switch (NaturezaDoAssunto.de(assunto)) {
            case UNICO ->
                switch (sentido) {
                    case "AMARELO" -> "amarelo";
                    case "VERMELHO" -> "vermelho";
                    default -> sentido;
                };
            case DISPONIBILIDADE -> AssuntoDoFato.DISPONIVEL.equals(sentido) ? "disponível" : "indisponível";
            case LIVRE -> sentido;
        };
    }
}
