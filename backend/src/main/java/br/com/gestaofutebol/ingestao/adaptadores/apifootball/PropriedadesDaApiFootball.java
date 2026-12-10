package br.com.gestaofutebol.ingestao.adaptadores.apifootball;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Conector da API-Football (ADR 0011).
 *
 * @param urlBase endereço da API (v3)
 * @param chave chave do painel do provedor ({@code API_FOOTBALL_CHAVE}); nunca no repositório nem em log
 * @param detalhesEmLote busca os detalhes (cartões) de até 20 jogos por requisição ({@code ids}). O plano
 *     gratuito não permite: com {@code false}, busca só o jogo do clube (reconhecido pelo adversário),
 *     para caber no limite por minuto
 * @param timeout tempo máximo de cada requisição HTTP
 * @param cacheDoCatalogo por quanto tempo as consultas feitas na hora (busca de equipe, campeonatos,
 *     elenco) reaproveitam a resposta, para poupar o limite diário do plano
 */
@ConfigurationProperties("gf.conectores.api-football")
public record PropriedadesDaApiFootball(
        URI urlBase, String chave, boolean detalhesEmLote, Duration timeout, Duration cacheDoCatalogo) {

    public PropriedadesDaApiFootball {
        urlBase = urlBase == null ? URI.create("https://v3.football.api-sports.io") : urlBase;
        chave = chave == null ? "" : chave.trim();
        timeout = timeout == null ? Duration.ofSeconds(20) : timeout;
        cacheDoCatalogo = cacheDoCatalogo == null ? Duration.ofHours(1) : cacheDoCatalogo;
    }

    @Override
    public String toString() {
        return "PropriedadesDaApiFootball[urlBase=" + urlBase + ", chave=" + (chave.isEmpty() ? "ausente" : "***")
                + ", detalhesEmLote=" + detalhesEmLote + ", timeout=" + timeout + ", cacheDoCatalogo=" + cacheDoCatalogo
                + "]";
    }
}
