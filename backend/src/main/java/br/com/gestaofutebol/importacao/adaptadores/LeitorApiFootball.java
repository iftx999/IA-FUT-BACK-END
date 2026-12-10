package br.com.gestaofutebol.importacao.adaptadores;

import br.com.gestaofutebol.importacao.dominio.DadosImportados;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Atleta;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Cartao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Competicao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Escalacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Escalado;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.LinhaDaClassificacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Partida;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Penalti;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Placar;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.PosicaoNoJogo;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Situacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Time;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.TipoDeCartao;
import br.com.gestaofutebol.importacao.dominio.DadosInvalidosException;
import br.com.gestaofutebol.importacao.dominio.LeitorDeDados;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lê o pacote do conector da API-Football ({@code api-football/v3}: jogos da temporada, detalhes da
 * rodada e classificação, como a API respondeu) e devolve o formato padrão.
 *
 * <ul>
 *   <li>Situação pelo código curto da API; código desconhecido recusa a coleta (nunca palpite).
 *   <li>Cartões só dos jogos com detalhes no pacote. Segundo amarelo entra como amarelo (a disciplina
 *       conta a expulsão), e o vermelho que a API registra junto, no mesmo minuto, é descartado. Minuto = tempo + acréscimo; fora de 0 a 150 (ex.: cartão no banco
 *       antes do jogo, que a API marca negativo) fica sem minuto.
 *   <li>Pênaltis (T027) também só dos jogos com detalhes: gol de pênalti e pênalti perdido, sem a
 *       disputa por pênaltis. Jogo sem detalhes fica sem a lista (a fonte não cobriu), não com lista vazia.
 *   <li>Escalações usadas (T029), também só dos jogos com detalhes: formação, os 11 titulares com posição e
 *       lugar na grade, e o banco. Time sem os 11 publicados fica sem escalação.
 *   <li>A API não dá id ao cartão: o id é jogo + atleta + tipo + ordem, estável se o minuto for corrigido.
 * </ul>
 */
@Component
class LeitorApiFootball implements LeitorDeDados {

    static final String CONECTOR = "api-football";
    private static final String FORMATO = "api-football/v3";
    private static final Pattern NUMERO_DA_RODADA = Pattern.compile("(\\d{1,2})\\s*$");

    private static final Pattern GRADE = Pattern.compile("(\\d{1,2}):(\\d{1,2})");

    private static final Set<String> AGENDADA = Set.of("TBD", "NS");
    private static final Set<String> EM_ANDAMENTO = Set.of("1H", "HT", "2H", "ET", "BT", "P", "SUSP", "INT", "LIVE");
    private static final Set<String> ENCERRADA = Set.of("FT", "AET", "PEN", "AWD", "WO");
    private static final Set<String> ADIADA = Set.of("PST", "CANC", "ABD");

    private final JsonMapper json;

    LeitorApiFootball(JsonMapper json) {
        this.json = json;
    }

    @Override
    public Set<String> conectores() {
        return Set.of(CONECTOR);
    }

    @Override
    public DadosImportados ler(byte[] conteudo) {
        JsonNode pacote;
        try {
            pacote = json.readTree(conteudo);
        } catch (JacksonException e) {
            throw new DadosInvalidosException("não é um JSON da API-Football", e);
        }
        if (pacote == null || !FORMATO.equals(texto(pacote.path("formato")))) {
            throw new DadosInvalidosException("pacote da API-Football sem o formato " + FORMATO);
        }
        int temporada = pacote.path("temporada").asInt();
        JsonNode jogos = pacote.path("jogos").path("response");
        Map<String, JsonNode> detalhes = new HashMap<>();
        for (JsonNode resposta : pacote.path("detalhes")) {
            for (JsonNode jogo : resposta.path("response")) {
                detalhes.put(jogo.path("fixture").path("id").asString(), jogo);
            }
        }
        String nomeDaLiga =
                jogos.isEmpty() ? null : texto(jogos.get(0).path("league").path("name"));
        Competicao competicao = new Competicao(
                pacote.path("liga").asString(),
                nomeDaLiga == null ? "Liga " + pacote.path("liga").asString() : nomeDaLiga,
                temporada);

        List<Partida> partidas = new ArrayList<>();
        for (JsonNode jogo : jogos) {
            partidas.add(
                    partida(jogo, detalhes.get(jogo.path("fixture").path("id").asString())));
        }
        return new DadosImportados(competicao, partidas, classificacao(pacote.path("classificacao")));
    }

    private static Partida partida(JsonNode jogo, JsonNode detalhe) {
        String id = jogo.path("fixture").path("id").asString();
        String onde = " (jogo " + id + " da API-Football)";
        String codigo = texto(jogo.path("fixture").path("status").path("short"));
        Situacao situacao = situacao(codigo, onde);
        Time mandante = time(jogo.path("teams").path("home"));
        Time visitante = time(jogo.path("teams").path("away"));
        Placar placar = null;
        if (situacao == Situacao.ENCERRADA || situacao == Situacao.EM_ANDAMENTO) {
            JsonNode gols = jogo.path("goals");
            boolean semGols = vazio(gols.path("home")) || vazio(gols.path("away"));
            if (semGols && situacao == Situacao.ENCERRADA) {
                throw new DadosInvalidosException("jogo encerrado sem placar" + onde);
            }
            // Em andamento sem gols informados: a API ainda não publicou o placar, que é 0 x 0.
            placar = semGols
                    ? new Placar(0, 0)
                    : new Placar(gols.path("home").asInt(), gols.path("away").asInt());
        }
        return new Partida(
                id,
                rodada(texto(jogo.path("league").path("round")), onde),
                Instant.ofEpochSecond(jogo.path("fixture").path("timestamp").asLong()),
                situacao,
                mandante,
                visitante,
                placar,
                detalhe == null ? List.of() : cartoes(id, detalhe.path("events"), mandante, visitante),
                detalhe == null ? null : penaltis(id, detalhe.path("events"), mandante, visitante),
                detalhe == null ? null : escalacoes(detalhe.path("lineups"), mandante, visitante));
    }

    private static List<Escalacao> escalacoes(JsonNode escalacoes, Time mandante, Time visitante) {
        Map<String, Escalacao> porTime = new LinkedHashMap<>();
        for (JsonNode e : escalacoes) {
            String time = e.path("team").path("id").asString();
            if (!(time.equals(mandante.id()) || time.equals(visitante.id()))) {
                continue;
            }
            List<Escalado> titulares = new ArrayList<>();
            for (JsonNode t : e.path("startXI")) {
                String nome = texto(t.path("player").path("name"));
                if (nome != null) {
                    Matcher grade = GRADE.matcher(
                            Objects.requireNonNullElse(texto(t.path("player").path("grid")), ""));
                    boolean naGrade = grade.matches();
                    titulares.add(new Escalado(
                            nome,
                            posicao(texto(t.path("player").path("pos"))),
                            naGrade ? Integer.valueOf(grade.group(1)) : null,
                            naGrade ? Integer.valueOf(grade.group(2)) : null));
                }
            }
            if (titulares.size() != DadosImportados.TITULARES) {
                continue;
            }
            List<String> reservas = new ArrayList<>();
            for (JsonNode r : e.path("substitutes")) {
                String nome = texto(r.path("player").path("name"));
                if (nome != null) {
                    reservas.add(nome);
                }
            }
            porTime.putIfAbsent(time, new Escalacao(time, texto(e.path("formation")), titulares, reservas));
        }
        return List.copyOf(porTime.values());
    }

    private static PosicaoNoJogo posicao(String codigo) {
        return switch (codigo == null ? "" : codigo) {
            case "G" -> PosicaoNoJogo.GOLEIRO;
            case "D" -> PosicaoNoJogo.DEFESA;
            case "M" -> PosicaoNoJogo.MEIO;
            case "F" -> PosicaoNoJogo.ATAQUE;
            default -> null;
        };
    }

    /**
     * Pênaltis cobrados no jogo: gol de pênalti ({@code Goal/Penalty}) e pênalti perdido ({@code
     * Goal/Missed Penalty}). A disputa por pênaltis fica de fora (comentário "Penalty Shootout" ou o
     * período de pênaltis), e o lance revisado pelo VAR só conta pelo gol ou pela perda registrados.
     */
    private static List<Penalti> penaltis(String jogo, JsonNode eventos, Time mandante, Time visitante) {
        List<Penalti> penaltis = new ArrayList<>();
        Map<String, Integer> ordem = new HashMap<>();
        for (JsonNode e : eventos) {
            String detalhe = texto(e.path("detail"));
            boolean convertido = "Penalty".equals(detalhe);
            if (!"Goal".equals(texto(e.path("type"))) || !(convertido || "Missed Penalty".equals(detalhe))) {
                continue;
            }
            String comentario = texto(e.path("comments"));
            if (comentario != null && comentario.toLowerCase(Locale.ROOT).contains("shootout")) {
                continue;
            }
            String nome = texto(e.path("player").path("name"));
            String time = e.path("team").path("id").asString();
            if (nome == null || !(time.equals(mandante.id()) || time.equals(visitante.id()))) {
                continue;
            }
            String atleta = texto(e.path("player").path("id"));
            String chave = jogo + "-penalti-" + (atleta != null ? atleta : slug(nome));
            int n = ordem.merge(chave, 1, Integer::sum);
            penaltis.add(
                    new Penalti(chave + "-" + n, new Atleta(atleta, nome), time, convertido, minuto(e.path("time"))));
        }
        return penaltis;
    }

    private static List<Cartao> cartoes(String jogo, JsonNode eventos, Time mandante, Time visitante) {
        List<JsonNode> doJogo = new ArrayList<>();
        for (JsonNode e : eventos) {
            String nome = texto(e.path("player").path("name"));
            String time = e.path("team").path("id").asString();
            boolean deQuemJoga = time.equals(mandante.id()) || time.equals(visitante.id());
            // Sem atleta ou de time que não joga a partida: não há a quem atribuir o cartão.
            if ("Card".equals(texto(e.path("type"))) && nome != null && deQuemJoga) {
                doJogo.add(e);
            }
        }
        List<Cartao> cartoes = new ArrayList<>();
        Map<String, Integer> ordem = new HashMap<>();
        for (JsonNode e : doJogo) {
            String detalhe = texto(e.path("detail"));
            boolean vermelho = "Red Card".equals(detalhe);
            if (vermelho && expulsaoPorSegundoAmarelo(e, doJogo)) {
                continue;
            }
            String nome = texto(e.path("player").path("name"));
            String atleta = texto(e.path("player").path("id"));
            String chave = jogo + "-" + (atleta != null ? atleta : slug(nome)) + "-"
                    + slug(detalhe == null ? "card" : detalhe);
            int n = ordem.merge(chave, 1, Integer::sum);
            cartoes.add(new Cartao(
                    chave + "-" + n,
                    new Atleta(atleta, nome),
                    e.path("team").path("id").asString(),
                    vermelho ? TipoDeCartao.VERMELHO : TipoDeCartao.AMARELO,
                    minuto(e.path("time"))));
        }
        return cartoes;
    }

    /**
     * A API registra a expulsão por dois amarelos como amarelo e vermelho no mesmo minuto. O vermelho aí
     * é só a consequência: a disciplina já conta os dois amarelos como expulsão, e importar os três
     * puniria duas vezes.
     */
    private static boolean expulsaoPorSegundoAmarelo(JsonNode vermelho, List<JsonNode> cartoes) {
        String atleta = quem(vermelho);
        List<JsonNode> amarelos = cartoes.stream()
                .filter(c -> !"Red Card".equals(texto(c.path("detail"))))
                .filter(c -> atleta.equals(quem(c)))
                .toList();
        return amarelos.size() >= 2
                && amarelos.stream().anyMatch(a -> a.path("time").equals(vermelho.path("time")));
    }

    private static String quem(JsonNode cartao) {
        String id = texto(cartao.path("player").path("id"));
        return id != null ? id : "nome:" + texto(cartao.path("player").path("name"));
    }

    private static Integer minuto(JsonNode tempo) {
        if (vazio(tempo.path("elapsed"))) {
            return null;
        }
        int minuto = tempo.path("elapsed").asInt()
                + (vazio(tempo.path("extra")) ? 0 : tempo.path("extra").asInt());
        return minuto >= 0 && minuto <= 150 ? minuto : null;
    }

    private static List<LinhaDaClassificacao> classificacao(JsonNode resposta) {
        JsonNode grupos = resposta.path("response").path(0).path("league").path("standings");
        if (grupos.size() != 1) {
            // Sem tabela ou com grupos (fase de grupos): não é a tabela de pontos corridos para conferir.
            return List.of();
        }
        List<LinhaDaClassificacao> linhas = new ArrayList<>();
        for (JsonNode l : grupos.get(0)) {
            linhas.add(new LinhaDaClassificacao(
                    time(l.path("team")),
                    l.path("rank").asInt(),
                    l.path("points").asInt(),
                    l.path("all").path("played").asInt()));
        }
        return linhas;
    }

    private static Situacao situacao(String codigo, String onde) {
        if (AGENDADA.contains(codigo)) {
            return Situacao.AGENDADA;
        }
        if (EM_ANDAMENTO.contains(codigo)) {
            return Situacao.EM_ANDAMENTO;
        }
        if (ENCERRADA.contains(codigo)) {
            return Situacao.ENCERRADA;
        }
        if (ADIADA.contains(codigo)) {
            return Situacao.ADIADA;
        }
        throw new DadosInvalidosException("situação desconhecida \"" + codigo + "\"" + onde);
    }

    private static int rodada(String rodada, String onde) {
        Matcher m = rodada == null ? null : NUMERO_DA_RODADA.matcher(rodada);
        if (m == null || !m.find()) {
            throw new DadosInvalidosException("rodada sem número: \"" + rodada + "\"" + onde);
        }
        return Integer.parseInt(m.group(1));
    }

    private static Time time(JsonNode t) {
        return new Time(texto(t.path("id")), texto(t.path("name")));
    }

    private static String slug(String s) {
        String semAcento = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    private static boolean vazio(JsonNode n) {
        return n == null || n.isMissingNode() || n.isNull();
    }

    private static String texto(JsonNode n) {
        if (vazio(n)) {
            return null;
        }
        String s = n.asString();
        return s == null || s.isBlank() ? null : s.trim();
    }
}
