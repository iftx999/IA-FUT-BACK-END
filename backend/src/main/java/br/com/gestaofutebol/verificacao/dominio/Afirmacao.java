package br.com.gestaofutebol.verificacao.dominio;

import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Um fato visto pela verificação cruzada: quem afirma, o que afirma e por onde a informação veio.
 *
 * @param dominio host da matéria ou da fonte, sem "www." (a mesma origem republicada não conta duas vezes)
 * @param trecho trecho normalizado que sustenta o fato (texto), para achar republicações
 * @param titulo título normalizado da matéria (texto), para achar republicações
 * @param referenciaEm quando o fato vale (publicação ou coleta)
 */
public record Afirmacao(
        UUID fatoId,
        UUID fonteId,
        TipoDeFonte tipoDaFonte,
        boolean fonteAtiva,
        BigDecimal peso,
        String dominio,
        String trecho,
        String titulo,
        String sentido,
        boolean especulado,
        Instant referenciaEm) {

    public Afirmacao {
        Objects.requireNonNull(fatoId);
        Objects.requireNonNull(fonteId);
        Objects.requireNonNull(tipoDaFonte);
        Objects.requireNonNull(sentido);
        Objects.requireNonNull(referenciaEm);
        peso = peso == null ? BigDecimal.ZERO : peso;
    }

    /** Confiança só pela própria fonte (sem olhar as outras). */
    public NivelDeConfianca confiancaPropria() {
        return especulado ? NivelDeConfianca.RUMOR : AtribuicaoDeConfianca.inicial(tipoDaFonte);
    }

    /** Conta para confirmar ou contestar outros fatos. */
    boolean participa() {
        return fonteAtiva && !especulado;
    }

    /**
     * Mesma origem: mesma fonte do catálogo, mesmo domínio, ou o mesmo trecho ou título (a mesma notícia
     * republicada por outro site).
     */
    boolean mesmaOrigemQue(Afirmacao outra) {
        return fonteId.equals(outra.fonteId)
                || iguais(dominio, outra.dominio)
                || iguais(trecho, outra.trecho)
                || iguais(titulo, outra.titulo);
    }

    private static boolean iguais(String a, String b) {
        return a != null && a.equals(b);
    }

    /** Host sem "www." e em minúsculas; nulo se não der para ler. */
    public static String dominioDe(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            String host = URI.create(url.strip()).getHost();
            if (host == null) {
                return null;
            }
            host = host.toLowerCase(Locale.ROOT);
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
