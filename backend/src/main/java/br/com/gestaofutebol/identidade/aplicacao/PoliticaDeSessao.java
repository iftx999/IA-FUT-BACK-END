package br.com.gestaofutebol.identidade.aplicacao;

import java.time.Duration;
import java.util.Objects;

/** Durações da sessão, vindas da configuração. */
public record PoliticaDeSessao(Duration duracaoAcesso, Duration duracaoRenovacao) {

    public PoliticaDeSessao {
        Objects.requireNonNull(duracaoAcesso, "duracaoAcesso");
        Objects.requireNonNull(duracaoRenovacao, "duracaoRenovacao");
        if (duracaoAcesso.isNegative() || duracaoAcesso.isZero()) {
            throw new IllegalArgumentException("duracaoAcesso deve ser positiva");
        }
        if (duracaoRenovacao.compareTo(duracaoAcesso) <= 0) {
            throw new IllegalArgumentException("duracaoRenovacao deve ser maior que duracaoAcesso");
        }
    }
}
