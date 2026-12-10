package br.com.gestaofutebol.ia.dominio;

import java.time.Instant;
import java.util.Objects;

/**
 * Texto (notícia, nota oficial) para extrair fatos.
 *
 * @param timeAlvo time de interesse, ou nulo
 * @param publicadoEm quando o texto foi publicado, ou nulo
 */
public record PedidoDeExtracao(String texto, FonteDoTexto fonte, String timeAlvo, Instant publicadoEm) {

    /** Mesmo limite do serviço. */
    public static final int TAMANHO_MAXIMO = 20_000;

    public PedidoDeExtracao {
        Objects.requireNonNull(fonte, "fonte");
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("texto vazio");
        }
        if (texto.length() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("texto com mais de " + TAMANHO_MAXIMO + " caracteres");
        }
    }

    /** @param tipo um dos tipos de fonte do catálogo (OFICIAL, API_ESPORTIVA, IMPRENSA...) */
    public record FonteDoTexto(String nome, String tipo) {}
}
