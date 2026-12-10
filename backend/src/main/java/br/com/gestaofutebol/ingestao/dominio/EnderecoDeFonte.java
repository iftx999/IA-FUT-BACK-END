package br.com.gestaofutebol.ingestao.dominio;

import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validação da URL de uma fonte informada pelo usuário (T020). Só http e https, com host, sem usuário e
 * senha na URL e sem endereço interno (localhost, rede privada, link-local): o servidor vai buscar essa
 * URL, e não pode ser usado para alcançar a rede interna. Hosts liberados por configuração (ex.: o
 * servidor local dos testes) passam.
 */
public final class EnderecoDeFonte {

    public static final int TAMANHO_MAXIMO = 500;
    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    private EnderecoDeFonte() {}

    /**
     * @return a URL normalizada
     * @throws IllegalArgumentException com o motivo, em português, se a URL não serve
     */
    public static URI validar(String url, Set<String> hostsLiberados) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Informe a URL da fonte.");
        }
        String texto = url.strip();
        if (texto.length() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("A URL pode ter no máximo " + TAMANHO_MAXIMO + " caracteres.");
        }
        URI uri;
        try {
            uri = new URI(texto);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL inválida: confira se começa com https:// e não tem espaços.");
        }
        String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!esquema.equals("https") && !esquema.equals("http")) {
            throw new IllegalArgumentException("A URL precisa começar com https:// (ou http://).");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("URL sem endereço do site.");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("A URL não pode ter usuário ou senha.");
        }
        String host = normalizarHost(uri.getHost());
        if (!hostsLiberados.contains(host) && interno(host)) {
            throw new IllegalArgumentException("Endereço interno não é aceito como fonte: use o endereço público.");
        }
        return uri.normalize();
    }

    /** Host em minúsculas, sem colchetes de IPv6 e em ASCII (nomes com acento viram punycode). */
    public static String normalizarHost(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        return h.contains(":") ? h : IDN.toASCII(h);
    }

    /** Nomes e IPs literais que apontam para dentro: loopback, rede privada, link-local, multicast. */
    public static boolean interno(String host) {
        String h = normalizarHost(host);
        if (h.equals("localhost")
                || h.endsWith(".localhost")
                || h.endsWith(".local")
                || h.endsWith(".internal")
                || h.endsWith(".lan")
                || !h.contains(".") && !h.contains(":")) {
            return true;
        }
        if (h.contains(":")) {
            // IPv6 literal: loopback, não especificado, local único (fc00::/7) e link-local (fe80::/10).
            return h.equals("::1")
                    || h.equals("::")
                    || h.startsWith("fc")
                    || h.startsWith("fd")
                    || h.startsWith("fe8")
                    || h.startsWith("fe9")
                    || h.startsWith("fea")
                    || h.startsWith("feb")
                    || h.startsWith("::ffff:");
        }
        var m = IPV4.matcher(h);
        if (!m.matches()) {
            return false;
        }
        int a = Integer.parseInt(m.group(1));
        int b = Integer.parseInt(m.group(2));
        return a == 0
                || a == 10
                || a == 127
                || a == 100 && b >= 64 && b <= 127
                || a == 169 && b == 254
                || a == 172 && b >= 16 && b <= 31
                || a == 192 && b == 168
                || a >= 224;
    }
}
