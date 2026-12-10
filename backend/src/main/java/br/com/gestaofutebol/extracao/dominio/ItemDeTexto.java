package br.com.gestaofutebol.extracao.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Um item lido da fonte (notícia do feed).
 *
 * @param chave identifica o item na fonte (hash do guid, do link ou do título): o mesmo item em outra
 *     coleta não é extraído de novo
 * @param url endereço da matéria, se houver
 * @param publicadoEm data de publicação informada pela fonte, se houver
 */
public record ItemDeTexto(String chave, String url, String titulo, String texto, Instant publicadoEm) {

    public static final int TAMANHO_MAXIMO_TITULO = 300;
    /** Mesmo limite do serviço de IA (título e texto juntos). */
    public static final int TAMANHO_MAXIMO_TEXTO = 19_000;

    public ItemDeTexto {
        if (chave == null || chave.length() != 64) {
            throw new IllegalArgumentException("chave do item inválida");
        }
        titulo = cortar(titulo == null ? "" : titulo.strip(), TAMANHO_MAXIMO_TITULO);
        texto = cortar(texto == null ? "" : texto.strip(), TAMANHO_MAXIMO_TEXTO);
        if (titulo.isEmpty() && texto.isEmpty()) {
            throw new IllegalArgumentException("item sem título nem texto");
        }
    }

    /** SHA-256 em hexadecimal do identificador do item na fonte. */
    public static String chaveDe(String identificador) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(identificador.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String cortar(String s, int maximo) {
        return s.length() <= maximo ? s : s.substring(0, maximo);
    }
}
