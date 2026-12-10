package br.com.gestaofutebol.verificacao.dominio;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;

/**
 * URL da fonte que pode ser mostrada: só esquema, host, porta e caminho. Query string, fragmento e
 * credenciais saem, porque é ali que costumam ir chaves de API e tokens. Endereço que não é http(s)
 * ou que não se consegue ler não é mostrado.
 */
public final class UrlPublica {

    public static final int TAMANHO_MAXIMO = 500;

    private UrlPublica() {}

    public static Optional<String> de(String url) {
        if (url == null || url.isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(url.trim());
            String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!esquema.equals("http") && !esquema.equals("https") || uri.getHost() == null) {
                return Optional.empty();
            }
            String caminho = uri.getRawPath() == null ? "" : uri.getRawPath();
            String limpa =
                    new URI(esquema, null, uri.getHost().toLowerCase(Locale.ROOT), uri.getPort(), null, null, null)
                                    .toString()
                            + caminho;
            return limpa.length() > TAMANHO_MAXIMO ? Optional.empty() : Optional.of(limpa);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }
}
