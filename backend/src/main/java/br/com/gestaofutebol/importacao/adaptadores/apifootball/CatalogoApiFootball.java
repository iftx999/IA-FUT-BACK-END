package br.com.gestaofutebol.importacao.adaptadores.apifootball;

import br.com.gestaofutebol.compartilhado.aplicacao.ServicoExternoException;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte;
import br.com.gestaofutebol.importacao.dominio.PosicaoGeral;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.ClienteApiFootball;
import br.com.gestaofutebol.ingestao.adaptadores.apifootball.PropriedadesDaApiFootball;
import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Catálogo da API-Football (T035). Campeonato importável é o de tipo "League" cujas rodadas da equipe
 * são todas "Regular Season - N": copas e campeonatos com fases ("1st Phase", "Semi-finals", "Finals")
 * ficam de fora, porque o formato padrão só tem rodada numerada. Respostas ficam em cache por
 * {@code gf.conectores.api-football.cache-do-catalogo}, para poupar o limite diário do plano.
 *
 * <p>Elenco (T036): {@code /players/squads} é o elenco atual, sem data de nascimento; a data vem de
 * {@code /players} por temporada, paginado de 20 em 20. O plano grátis só libera algumas temporadas e
 * as 3 primeiras páginas: o que ele recusar vira aviso, e o gestor informa a data que faltar.
 */
@Component
class CatalogoApiFootball implements CatalogoDaFonte {

    static final String CONECTOR = "api-football";
    private static final Pattern RODADA_REGULAR = Pattern.compile("^Regular Season - (\\d{1,2})$");

    private static final Map<String, PosicaoGeral> POSICOES = Map.of(
            "Goalkeeper", PosicaoGeral.GOLEIRO,
            "Defender", PosicaoGeral.DEFENSOR,
            "Midfielder", PosicaoGeral.MEIO_CAMPISTA,
            "Attacker", PosicaoGeral.ATACANTE);
    /** Trava de segurança: a API pagina de 20 em 20 e um elenco não passa de algumas páginas. */
    private static final int PAGINAS_NO_MAXIMO = 10;

    private record EmCache(Instant ate, JsonNode resposta) {}

    private record NascimentosEmCache(Instant ate, Nascimentos nascimentos) {}

    private final ClienteApiFootball api;
    private final PropriedadesDaApiFootball propriedades;
    private final Clock relogio;
    private final Map<String, EmCache> cache = new ConcurrentHashMap<>();
    /** Também guarda a recusa do plano, para não gastar requisição repetindo o que já foi recusado. */
    private final Map<String, NascimentosEmCache> nascimentosEmCache = new ConcurrentHashMap<>();

    CatalogoApiFootball(ClienteApiFootball api, PropriedadesDaApiFootball propriedades, Clock relogio) {
        this.api = api;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public String conector() {
        return CONECTOR;
    }

    @Override
    public List<EquipeNaFonte> buscarEquipes(String nome) {
        String termo = nome == null ? "" : nome.trim();
        if (termo.length() < 3) {
            // A API só busca com 3 letras ou mais.
            return List.of();
        }
        List<EquipeNaFonte> equipes = new ArrayList<>();
        for (JsonNode e : get("/teams?search=" + URLEncoder.encode(termo, StandardCharsets.UTF_8))
                .path("response")) {
            JsonNode t = e.path("team");
            equipes.add(
                    new EquipeNaFonte(t.path("id").asString(), t.path("name").asString(), texto(t.path("country"))));
        }
        return equipes;
    }

    @Override
    public List<CampeonatoNaFonte> campeonatos(String equipeId, int temporada) {
        exigirId(equipeId);
        List<CampeonatoNaFonte> campeonatos = new ArrayList<>();
        for (JsonNode c :
                get("/leagues?team=" + equipeId + "&season=" + temporada).path("response")) {
            JsonNode liga = c.path("league");
            String id = liga.path("id").asString();
            JsonNode daTemporada = null;
            for (JsonNode s : c.path("seasons")) {
                if (s.path("year").asInt() == temporada) {
                    daTemporada = s;
                }
            }
            String motivo = null;
            if (!"League".equals(liga.path("type").asString())) {
                motivo = "Copa com mata-mata: o importador ainda só entende rodadas numeradas.";
            } else if (!rodadasRegulares(id, temporada, equipeId)) {
                motivo = "Tem fases (ex.: semifinal e final) que o importador ainda não entende.";
            }
            campeonatos.add(new CampeonatoNaFonte(
                    id,
                    liga.path("name").asString(),
                    texto(c.path("country").path("name")),
                    daTemporada == null ? null : data(daTemporada.path("start")),
                    daTemporada == null ? null : data(daTemporada.path("end")),
                    motivo == null,
                    motivo));
        }
        campeonatos.sort(
                Comparator.comparing(CampeonatoNaFonte::importavel).reversed().thenComparing(CampeonatoNaFonte::nome));
        return campeonatos;
    }

    @Override
    public List<JogoNaFonte> jogosDaEquipe(String campeonatoId, int temporada, String equipeId) {
        exigirId(campeonatoId);
        exigirId(equipeId);
        List<JogoNaFonte> jogos = new ArrayList<>();
        for (JsonNode j : jogosDaEquipeNaApi(campeonatoId, temporada, equipeId)) {
            Matcher rodada =
                    RODADA_REGULAR.matcher(j.path("league").path("round").asString());
            if (!rodada.matches()) {
                continue;
            }
            jogos.add(new JogoNaFonte(
                    j.path("fixture").path("id").asString(),
                    Integer.parseInt(rodada.group(1)),
                    Instant.ofEpochSecond(j.path("fixture").path("timestamp").asLong()),
                    equipe(j.path("teams").path("home")),
                    equipe(j.path("teams").path("away"))));
        }
        return jogos;
    }

    @Override
    public String urlDaFonte(String campeonatoId, int temporada) {
        exigirId(campeonatoId);
        return propriedades.urlBase() + "/fixtures?league=" + campeonatoId + "&season=" + temporada;
    }

    @Override
    public List<AtletaNaFonte> elenco(String equipeId) {
        exigirId(equipeId);
        List<AtletaNaFonte> atletas = new ArrayList<>();
        for (JsonNode equipe : get("/players/squads?team=" + equipeId).path("response")) {
            for (JsonNode a : equipe.path("players")) {
                String id = texto(a.path("id"));
                String nome = texto(a.path("name"));
                if (id == null || nome == null || nome.isBlank()) {
                    continue;
                }
                JsonNode numero = a.path("number");
                atletas.add(new AtletaNaFonte(
                        id,
                        nome.strip(),
                        numero.isNumber() ? numero.asInt() : null,
                        POSICOES.get(texto(a.path("position")))));
            }
        }
        return atletas;
    }

    @Override
    public Nascimentos nascimentos(String equipeId, int temporada) {
        exigirId(equipeId);
        String chave = equipeId + "/" + temporada;
        Instant agora = Instant.now(relogio);
        NascimentosEmCache guardado = nascimentosEmCache.get(chave);
        if (guardado != null && guardado.ate().isAfter(agora)) {
            return guardado.nascimentos();
        }
        Map<String, LocalDate> datas = new HashMap<>();
        String aviso = null;
        int total = 1;
        for (int pagina = 1; pagina <= Math.min(total, PAGINAS_NO_MAXIMO); pagina++) {
            JsonNode resposta;
            try {
                resposta = get(
                        "/players?team=" + equipeId + "&season=" + temporada + (pagina == 1 ? "" : "&page=" + pagina));
            } catch (ServicoExternoException e) {
                if (!(e.getCause() instanceof ColetaRecusadaException)) {
                    throw e;
                }
                aviso = pagina == 1
                        ? "A API-Football não liberou as datas de nascimento de " + temporada
                                + " (o plano contratado não dá acesso). Informe a data ao adicionar."
                        : "A API-Football liberou só parte das datas de nascimento de " + temporada
                                + " (o plano contratado limita as páginas). Informe as que faltarem.";
                break;
            }
            total = resposta.path("paging").path("total").asInt(1);
            for (JsonNode r : resposta.path("response")) {
                String id = texto(r.path("player").path("id"));
                LocalDate data = data(r.path("player").path("birth").path("date"));
                if (id != null && data != null) {
                    datas.put(id, data);
                }
            }
        }
        Nascimentos nascimentos = new Nascimentos(datas, aviso);
        if (!propriedades.cacheDoCatalogo().isZero()) {
            nascimentosEmCache.put(
                    chave, new NascimentosEmCache(agora.plus(propriedades.cacheDoCatalogo()), nascimentos));
        }
        return nascimentos;
    }

    private boolean rodadasRegulares(String campeonatoId, int temporada, String equipeId) {
        JsonNode jogos = jogosDaEquipeNaApi(campeonatoId, temporada, equipeId);
        if (jogos.isEmpty()) {
            return false;
        }
        for (JsonNode j : jogos) {
            if (!RODADA_REGULAR
                    .matcher(j.path("league").path("round").asString())
                    .matches()) {
                return false;
            }
        }
        return true;
    }

    private JsonNode jogosDaEquipeNaApi(String campeonatoId, int temporada, String equipeId) {
        return get("/fixtures?league=" + campeonatoId + "&season=" + temporada + "&team=" + equipeId)
                .path("response");
    }

    private JsonNode get(String caminho) {
        Instant agora = Instant.now(relogio);
        EmCache guardado = cache.get(caminho);
        if (guardado != null && guardado.ate().isAfter(agora)) {
            return guardado.resposta();
        }
        JsonNode resposta;
        try {
            resposta = api.get(caminho);
        } catch (RuntimeException e) {
            throw new ServicoExternoException("A API-Football não respondeu à consulta: " + e.getMessage(), e);
        }
        if (!propriedades.cacheDoCatalogo().isZero()) {
            cache.put(caminho, new EmCache(agora.plus(propriedades.cacheDoCatalogo()), resposta));
        }
        return resposta;
    }

    private static EquipeNaFonte equipe(JsonNode t) {
        return new EquipeNaFonte(t.path("id").asString(), t.path("name").asString(), null);
    }

    private static void exigirId(String id) {
        if (id == null || !id.matches("\\d{1,9}")) {
            throw new IllegalArgumentException("id da API-Football inválido: " + id);
        }
    }

    private static LocalDate data(JsonNode n) {
        try {
            return n.isMissingNode() || n.isNull() ? null : LocalDate.parse(n.asString());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String texto(JsonNode n) {
        return n.isMissingNode() || n.isNull() ? null : n.asString();
    }
}
