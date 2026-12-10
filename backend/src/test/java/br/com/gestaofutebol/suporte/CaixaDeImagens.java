package br.com.gestaofutebol.suporte;

import java.util.Base64;

/** Imagens mínimas válidas e inválidas para os testes de escudo. */
public final class CaixaDeImagens {

    /** PNG 1x1 transparente. */
    public static final byte[] PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    /** GIF 1x1: tipo de imagem que o escudo não aceita. */
    public static final byte[] GIF =
            Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7");

    /** SVG com script: recusado mesmo dizendo ser imagem. */
    public static final byte[] SVG =
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes();

    private CaixaDeImagens() {}

    /** PNG com a assinatura certa e {@code tamanho} bytes no total. */
    public static byte[] pngDeTamanho(int tamanho) {
        byte[] b = new byte[tamanho];
        System.arraycopy(PNG, 0, b, 0, Math.min(PNG.length, tamanho));
        return b;
    }
}
