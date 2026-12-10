package br.com.gestaofutebol.carga.dominio;

import java.util.UUID;

/** Tempo de um atleta em campo numa partida, do minuto {@code entrada} ao {@code saida}. */
public record Participacao(UUID atletaId, boolean titular, int entrada, int saida, boolean expulso) {

    public int minutos() {
        return saida - entrada;
    }
}
