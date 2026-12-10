package br.com.gestaofutebol.ia.adaptadores.http;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Serviço de IA (T021).
 *
 * @param url endereço do serviço ({@code IA_URL})
 * @param token token de serviço ({@code IA_TOKEN_SERVICO}); nunca no repositório nem em log
 * @param timeout tempo máximo de cada chamada; o LLM pode levar dezenas de segundos
 */
@ConfigurationProperties("gf.ia")
public record PropriedadesDoServicoDeIa(URI url, String token, Duration timeout) {

    public PropriedadesDoServicoDeIa {
        url = url == null ? URI.create("http://localhost:8090") : url;
        token = token == null ? "" : token.trim();
        timeout = timeout == null ? Duration.ofSeconds(180) : timeout;
    }

    @Override
    public String toString() {
        return "PropriedadesDoServicoDeIa[url=" + url + ", token=" + (token.isEmpty() ? "ausente" : "***")
                + ", timeout=" + timeout + "]";
    }
}
