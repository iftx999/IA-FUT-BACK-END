package br.com.gestaofutebol.ingestao.adaptadores.rss;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Conector de feeds RSS e Atom (T020).
 *
 * @param timeout tempo máximo de cada requisição
 * @param tamanhoMaximo maior feed aceito, em bytes
 * @param hostsLiberados hosts internos aceitos mesmo assim (só para ambiente de teste ou rede do clube)
 */
@ConfigurationProperties("gf.conectores.rss")
public record PropriedadesDoRss(Duration timeout, Integer tamanhoMaximo, Set<String> hostsLiberados) {

    public PropriedadesDoRss {
        timeout = timeout == null ? Duration.ofSeconds(15) : timeout;
        tamanhoMaximo = tamanhoMaximo == null ? 2 * 1024 * 1024 : tamanhoMaximo;
        hostsLiberados = hostsLiberados == null
                ? Set.of()
                : hostsLiberados.stream()
                        .filter(h -> h != null && !h.isBlank())
                        .map(h -> h.strip().toLowerCase(java.util.Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet());
    }
}
