package br.com.gestaofutebol.adversario.dominio;

/** Resultado de uma partida do ponto de vista do adversário. */
public enum Resultado {
    VITORIA,
    EMPATE,
    DERROTA;

    public static Resultado de(int golsPro, int golsContra) {
        if (golsPro > golsContra) {
            return VITORIA;
        }
        return golsPro == golsContra ? EMPATE : DERROTA;
    }
}
