package br.com.gestaofutebol.ingestao.adaptadores.apifootball;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import br.com.gestaofutebol.ingestao.dominio.ConectorDeFonte;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.DadoBruto;
import br.com.gestaofutebol.ingestao.dominio.PartidaParaColeta;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Busca na API-Football (ADR 0011) a competição da fonte e empacota as respostas originais num só
 * documento ({@value #FORMATO}), que o leitor da importação traduz:
 *
 * <ol>
 *   <li>{@code /fixtures?league&season}: todos os jogos da temporada (calendário e placares);
 *   <li>{@code /fixtures?ids} (ou {@code id}): detalhes, com os cartões, dos jogos já iniciados da rodada
 *       do jogo do clube;
 *   <li>{@code /standings?league&season}: a classificação oficial (T015).
 * </ol>
 *
 * <p>A URL da fonte diz a liga e a temporada (ex.: {@code
 * https://v3.football.api-sports.io/fixtures?league=71&season=2026}): mudar de temporada é dado, não
 * código. Erro de credencial, de plano ou de parâmetro recusa a coleta (repetir não adianta); limite
 * de requisições e falha do servidor deixam a ingestão tentar de novo.
 */
@Component
class ConectorApiFootball implements ConectorDeFonte {

    static final String CODIGO = "api-football";
    static final String FORMATO = "api-football/v3";
    private static final int JOGOS_POR_LOTE = 20;
    /** Jogo que ainda não começou (ou não vai acontecer) não tem cartões para buscar. */
    private static final Set<String> SEM_DETALHES = Set.of("TBD", "NS", "PST", "CANC");

    private final ClienteApiFootball api;
    private final PropriedadesDaApiFootball propriedades;
    private final JsonMapper json;

    ConectorApiFootball(ClienteApiFootball api, PropriedadesDaApiFootball propriedades, JsonMapper json) {
        this.api = api;
        this.propriedades = propriedades;
        this.json = json;
    }

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public String descricao() {
        return "API-Football (calendário, resultados e cartões)";
    }

    @Override
    public String exemploDeUrl() {
        return propriedades.urlBase() + "/fixtures?league=71&season=2026";
    }

    /** A URL só diz a liga e a temporada: as consultas vão sempre ao endereço configurado da API. */
    @Override
    public void verificarUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Informe a URL com a liga e a temporada, ex.: " + exemploDeUrl());
        }
        Map<String, String> parametros;
        try {
            parametros = parametrosDa(url);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("URL inválida. Exemplo: " + exemploDeUrl());
        }
        if (!numero(parametros.get("league")) || !numero(parametros.get("season"))) {
            throw new IllegalArgumentException(
                    "A URL da API-Football precisa de league e season, ex.: " + exemploDeUrl());
        }
    }

    @Override
    public DadoBruto buscar(ContextoDeColeta contexto) {
        Map<String, String> parametros = parametrosDa(contexto.fonte().url());
        String liga = parametros.get("league");
        String temporada = parametros.get("season");
        if (!numero(liga) || !numero(temporada)) {
            throw new ColetaRecusadaException("a URL da fonte precisa de league e season, ex.: "
                    + propriedades.urlBase() + "/fixtures?league=71&season=2026");
        }
        String daTemporada = "/fixtures?league=" + liga + "&season=" + temporada;
        JsonNode jogos = api.get(daTemporada);
        List<JsonNode> daRodada =
                rodadaDoJogo(jogos.path("response"), contexto.partida().dataHora());
        List<JsonNode> detalhes = new ArrayList<>();
        for (String consulta : consultasDeDetalhes(daRodada, contexto.partida())) {
            detalhes.add(api.get(consulta));
        }
        JsonNode classificacao = api.get("/standings?league=" + liga + "&season=" + temporada);

        ObjectNode pacote = json.createObjectNode();
        pacote.put("formato", FORMATO);
        pacote.put("liga", Integer.parseInt(liga));
        pacote.put("temporada", Integer.parseInt(temporada));
        pacote.put(
                "rodada",
                daRodada.isEmpty()
                        ? null
                        : daRodada.getFirst().path("league").path("round").asString());
        pacote.set("jogos", jogos);
        pacote.putArray("detalhes").addAll(detalhes);
        pacote.set("classificacao", classificacao);
        return new DadoBruto(json.writeValueAsBytes(pacote), "application/json", propriedades.urlBase() + daTemporada);
    }

    /** Jogos da rodada cujo início é o mais próximo do jogo do clube (o calendário ainda não liga os ids). */
    static List<JsonNode> rodadaDoJogo(JsonNode jogos, Instant inicioDoJogo) {
        JsonNode maisProximo = null;
        long menorDistancia = Long.MAX_VALUE;
        for (JsonNode j : jogos) {
            long distancia = Math.abs(j.path("fixture").path("timestamp").asLong() - inicioDoJogo.getEpochSecond());
            if (distancia < menorDistancia) {
                menorDistancia = distancia;
                maisProximo = j;
            }
        }
        if (maisProximo == null) {
            return List.of();
        }
        String rodada = maisProximo.path("league").path("round").asString();
        List<JsonNode> daRodada = new ArrayList<>();
        jogos.forEach(j -> {
            if (rodada.equals(j.path("league").path("round").asString())) {
                daRodada.add(j);
            }
        });
        return daRodada;
    }

    private List<String> consultasDeDetalhes(List<JsonNode> daRodada, PartidaParaColeta partida) {
        List<JsonNode> iniciados = daRodada.stream()
                .filter(j -> !SEM_DETALHES.contains(
                        j.path("fixture").path("status").path("short").asString()))
                .sorted(Comparator.comparingLong(
                        j -> j.path("fixture").path("id").asLong()))
                .toList();
        List<String> consultas = new ArrayList<>();
        if (propriedades.detalhesEmLote()) {
            for (int i = 0; i < iniciados.size(); i += JOGOS_POR_LOTE) {
                List<String> ids = iniciados.subList(i, Math.min(i + JOGOS_POR_LOTE, iniciados.size())).stream()
                        .map(j -> j.path("fixture").path("id").asString())
                        .toList();
                consultas.add("/fixtures?ids=" + String.join("-", ids));
            }
            return consultas;
        }
        // Plano gratuito (sem lote e com limite por minuto baixo): só o jogo do clube, reconhecido pelo
        // nome do adversário e pelo horário mais próximo. Sem reconhecer, a coleta segue sem cartões.
        String adversario = TextoDeBusca.normalizar(partida.adversarioNome());
        long inicio = partida.dataHora().getEpochSecond();
        iniciados.stream()
                .filter(j -> adversario.equals(TextoDeBusca.normalizar(
                                j.path("teams").path("home").path("name").asString()))
                        || adversario.equals(TextoDeBusca.normalizar(
                                j.path("teams").path("away").path("name").asString())))
                .min(Comparator.comparingLong(
                        j -> Math.abs(j.path("fixture").path("timestamp").asLong() - inicio)))
                .ifPresent(j -> consultas.add(
                        "/fixtures?id=" + j.path("fixture").path("id").asString()));
        return consultas;
    }

    private static Map<String, String> parametrosDa(String url) {
        Map<String, String> parametros = new HashMap<>();
        if (url == null) {
            return parametros;
        }
        String consulta;
        try {
            consulta = URI.create(url.trim()).getRawQuery();
        } catch (IllegalArgumentException e) {
            return parametros;
        }
        if (consulta == null) {
            return parametros;
        }
        for (String par : consulta.split("&")) {
            int igual = par.indexOf('=');
            if (igual > 0) {
                parametros.put(
                        URLDecoder.decode(par.substring(0, igual), StandardCharsets.UTF_8),
                        URLDecoder.decode(par.substring(igual + 1), StandardCharsets.UTF_8));
            }
        }
        return parametros;
    }

    private static boolean numero(String s) {
        return s != null && s.matches("\\d{1,6}");
    }
}
