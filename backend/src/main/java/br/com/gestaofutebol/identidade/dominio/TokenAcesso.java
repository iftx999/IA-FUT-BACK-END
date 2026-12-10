package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;

/** Token de acesso de curta duração (JWT). */
public record TokenAcesso(String valor, Instant expiraEm) {

    @Override
    public String toString() {
        return "TokenAcesso[expiraEm=" + expiraEm + "]";
    }
}
