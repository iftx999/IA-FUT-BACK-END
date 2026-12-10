package br.com.gestaofutebol.calendario.dominio;

/** Gols de mandante e visitante. */
public record Placar(int golsMandante, int golsVisitante) {

    public Placar {
        if (golsMandante < 0 || golsVisitante < 0) {
            throw new IllegalArgumentException("o placar não pode ter gols negativos");
        }
    }
}
