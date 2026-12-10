package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calcula o dossiê do adversário (T024). Determinístico: as mesmas partidas e fatos dão sempre o mesmo
 * dossiê. Nada é estimado: o que as fontes não entregam sai como "sem dado".
 *
 * <ul>
 *   <li>Só entram partidas ENCERRADAS da competição, antes da data da partida de referência.
 *   <li>Forma: os últimos {@code jogosNaForma} jogos. Desempenho: todos os jogos, e separados por mando.
 *   <li>Formação: a mais citada pelas fontes (provável escalação e mudança tática). Fato substituído ou
 *       de fonte desativada não conta.
 *   <li>Jogador: a situação vem do fato mais recente sobre ele (lesão, suspensão, retorno). Fato
 *       substituído, contestado ou de fonte desativada não conta; se o mais recente está em conflito, a
 *       situação é INCERTO.
 *   <li>Pênaltis (T027): fatos de cobrança nas partidas que entraram no dossiê. Fato substituído,
 *       contestado, em conflito ou de fonte desativada não conta; o mesmo lance em duas fontes (partida,
 *       minuto e cobrador) conta uma vez. Abaixo de {@code minimoDePenaltis} cobranças, "sem dado".
 *   <li>Mais utilizados (T029): quem mais foi titular nas escalações que as fontes trouxeram dos últimos
 *       {@code jogosNaForma} jogos.
 * </ul>
 */
public final class CalculoDoDossie {

    public static final String SEM_JOGOS = "Nenhum jogo encerrado do adversário na competição até a data";
    public static final String SEM_JOGOS_EM_CASA = "Nenhum jogo encerrado do adversário como mandante";
    public static final String SEM_JOGOS_FORA = "Nenhum jogo encerrado do adversário como visitante";
    public static final String SEM_FORMACAO = "Nenhuma fonte informou a formação do adversário";
    public static final String SEM_ESCALACOES = "As fontes do clube não entregam as escalações do adversário";
    public static final String SEM_MINUTOS = "As fontes do clube não entregam os minutos dos jogadores do adversário";
    public static final String SEM_GOLS = "As fontes do clube não entregam gols e assistências do adversário";
    public static final String SEM_CARTOES = "As fontes do clube não entregam os cartões dos jogadores do adversário";
    public static final String SEM_FORMA = "As fontes do clube não entregam o desempenho individual do adversário";

    private static final Pattern FORMACAO = Pattern.compile("(?<![\\d-])([1-6](?:-[1-6]){2,4})(?![\\d-])");
    private static final Set<TipoDeFato> TATICOS = Set.of(TipoDeFato.PROVAVEL_ESCALACAO, TipoDeFato.MUDANCA_TATICA);

    /**
     * @param partida a partida de referência (o próximo jogo contra o adversário)
     * @param partidasDoAdversario partidas do adversário na competição, em qualquer situação
     * @param fatosDoResultado por partida, os fatos de resultado que a alimentaram
     * @param fatosDoTime fatos que citam o adversário
     * @param nomesDosTimes nome de cada time das partidas, pelo id
     */
    public record Entrada(
            Partida partida,
            UUID adversarioId,
            String adversarioNome,
            List<Partida> partidasDoAdversario,
            Map<UUID, List<UUID>> fatosDoResultado,
            List<FatoVerificado> fatosDoTime,
            Map<UUID, String> nomesDosTimes) {}

    private final int jogosNaForma;
    private final int minimoDePenaltis;

    public CalculoDoDossie(int jogosNaForma) {
        this(jogosNaForma, 1);
    }

    public CalculoDoDossie(int jogosNaForma, int minimoDePenaltis) {
        if (jogosNaForma < 1) {
            throw new IllegalArgumentException("a forma precisa de pelo menos um jogo");
        }
        if (minimoDePenaltis < 1) {
            throw new IllegalArgumentException("o mínimo de pênaltis é pelo menos um");
        }
        this.jogosNaForma = jogosNaForma;
        this.minimoDePenaltis = minimoDePenaltis;
    }

    public DossieDoAdversario calcular(Entrada e) {
        Objects.requireNonNull(e, "entrada");
        UUID adversario = e.adversarioId();
        Instant referencia = e.partida().dataHora();
        List<JogoRecente> jogos = e.partidasDoAdversario().stream()
                .filter(p -> p.situacao() == SituacaoPartida.ENCERRADA && p.placar() != null)
                .filter(p -> p.competicaoId().equals(e.partida().competicaoId()))
                .filter(p -> p.dataHora().isBefore(referencia)
                        && !p.id().equals(e.partida().id()))
                .filter(p -> adversario.equals(p.mandanteId()) || adversario.equals(p.visitanteId()))
                .map(p -> jogo(p, adversario, e.nomesDosTimes()))
                .sorted(Comparator.comparing(JogoRecente::dataHora).reversed().thenComparing(JogoRecente::partidaId))
                .toList();

        List<JogoRecente> recentes = jogos.subList(0, Math.min(jogosNaForma, jogos.size()));
        Metrica<List<JogoRecente>> forma =
                recentes.isEmpty() ? Metrica.semDado(SEM_JOGOS) : Metrica.de(recentes, origens(recentes, e));
        List<JogoRecente> emCasa = jogos.stream().filter(JogoRecente::mandante).toList();
        List<JogoRecente> fora = jogos.stream().filter(j -> !j.mandante()).toList();

        return new DossieDoAdversario(
                DossieDoAdversario.FORMATO_ATUAL,
                e.partida().id(),
                e.partida().competicaoId(),
                adversario,
                e.adversarioNome(),
                referencia,
                forma,
                desempenho(jogos, SEM_JOGOS, e),
                desempenho(emCasa, SEM_JOGOS_EM_CASA, e),
                desempenho(fora, SEM_JOGOS_FORA, e),
                formacoes(recentes, e.fatosDoTime()),
                maisUtilizados(recentes, e.fatosDoTime()),
                jogadores(e.fatosDoTime()),
                new BolaParada(
                        penaltis(jogos, e.fatosDoTime()),
                        Metrica.semDado(BolaParada.SEM_FALTAS),
                        Metrica.semDado(BolaParada.SEM_ESCANTEIOS)));
    }

    /** Os 11 que mais foram titulares nos jogos recentes com escalação; no empate, quem jogou por último. */
    private static Metrica<List<String>> maisUtilizados(List<JogoRecente> recentes, List<FatoVerificado> fatos) {
        List<EscalacaoUsada> usadas = usadasNosRecentes(recentes, fatos);
        if (usadas.isEmpty()) {
            return Metrica.semDado(SEM_ESCALACOES);
        }
        Map<String, Integer> vezes = new LinkedHashMap<>();
        for (EscalacaoUsada u : usadas) {
            for (String nome : u.nomes()) {
                vezes.merge(NomeDeJogador.achar(nome, vezes.keySet()).orElse(nome), 1, Integer::sum);
            }
        }
        List<String> nomes = vezes.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(DesenhoDaFormacao.TITULARES)
                .map(Map.Entry::getKey)
                .toList();
        List<Origem> origens = new ArrayList<>();
        usadas.forEach(u -> {
            origens.add(Origem.partida(u.partidaId()));
            origens.add(Origem.fato(u.fatoId()));
        });
        return Metrica.de(nomes, origens);
    }

    private static List<EscalacaoUsada> usadasNosRecentes(List<JogoRecente> recentes, List<FatoVerificado> fatos) {
        Map<UUID, Instant> jogos = new LinkedHashMap<>();
        recentes.forEach(j -> jogos.put(j.partidaId(), j.dataHora()));
        return escalacoesUsadas(fatos, jogos::get);
    }

    /** Jogos do time com a formação que o oponente usou em cada um, lida dos fatos dele (T030). */
    public static List<CalculoDoCruzamento.JogoDoClube> comFormacaoDoOponente(
            List<Partida> jogos, UUID time, List<FatoVerificado> dosOponentes) {
        Map<UUID, Instant> datas = new LinkedHashMap<>();
        jogos.forEach(p -> datas.put(p.id(), p.dataHora()));
        Map<UUID, EscalacaoUsada> usadas = new LinkedHashMap<>();
        escalacoesUsadas(dosOponentes, datas::get).forEach(u -> usadas.put(u.partidaId(), u));
        return jogos.stream()
                .map(p -> {
                    boolean mandante = time.equals(p.mandanteId());
                    EscalacaoUsada u = usadas.get(p.id());
                    boolean conhecida = u != null && u.formacao() != null;
                    return new CalculoDoCruzamento.JogoDoClube(
                            p.id(),
                            mandante ? p.placar().golsMandante() : p.placar().golsVisitante(),
                            mandante ? p.placar().golsVisitante() : p.placar().golsMandante(),
                            conhecida ? u.formacao() : null,
                            conhecida ? u.fatoId() : null,
                            conhecida ? u.selo() : null);
                })
                .toList();
    }

    /**
     * Escalações usadas, uma por partida, da mais recente. Com mais de uma fonte, vale a de selo mais forte.
     *
     * @param dataDaPartida nula para partida que não interessa
     */
    static List<EscalacaoUsada> escalacoesUsadas(List<FatoVerificado> fatos, Function<UUID, Instant> dataDaPartida) {
        Map<UUID, EscalacaoUsada> porPartida = new LinkedHashMap<>();
        for (FatoVerificado f : porReferencia(fatos)) {
            Instant data = f.partidaId() == null ? null : dataDaPartida.apply(f.partidaId());
            if (f.tipo() != TipoDeFato.ESCALACAO || !conta(f) || data == null) {
                continue;
            }
            EscalacaoUsada.de(f, data)
                    .ifPresent(u -> porPartida.merge(
                            u.partidaId(),
                            u,
                            (x, y) -> Selos.maisForte(List.of(x.selo(), y.selo())) == x.selo() ? x : y));
        }
        return porPartida.values().stream()
                .sorted(Comparator.comparing(EscalacaoUsada::dataHora)
                        .reversed()
                        .thenComparing(EscalacaoUsada::partidaId))
                .toList();
    }

    /** Um lance de pênalti, com os fatos (de uma ou mais fontes) que o registram. */
    private record Lance(String cobrador, boolean convertido, Instant quando, UUID partidaId, List<UUID> fatos) {}

    private Metrica<BolaParada.Penaltis> penaltis(List<JogoRecente> jogos, List<FatoVerificado> fatos) {
        Map<UUID, Instant> datas = new LinkedHashMap<>();
        jogos.forEach(j -> datas.put(j.partidaId(), j.dataHora()));
        Map<String, Lance> lances = new LinkedHashMap<>();
        for (FatoVerificado f :
                fatos.stream().sorted(Comparator.comparing(FatoVerificado::id)).toList()) {
            String atleta = f.valor().get("atleta");
            String resultado = f.valor().get("resultado");
            if (f.tipo() != TipoDeFato.PENALTI
                    || !conta(f)
                    || f.situacao() == SituacaoDoFato.CONTESTADO
                    || f.situacao() == SituacaoDoFato.EM_CONFLITO
                    || f.partidaId() == null
                    || !datas.containsKey(f.partidaId())
                    || atleta == null
                    || atleta.isBlank()
                    || resultado == null) {
                continue;
            }
            String minuto = f.valor().get("minuto");
            String chave = minuto == null
                    ? f.id().toString()
                    : f.partidaId() + ":" + minuto + ":" + TextoDeBusca.normalizar(atleta);
            Lance anterior = lances.get(chave);
            List<UUID> ids = new ArrayList<>(anterior == null ? List.of() : anterior.fatos());
            ids.add(f.id());
            lances.put(
                    chave,
                    anterior != null
                            ? new Lance(
                                    anterior.cobrador(),
                                    anterior.convertido(),
                                    anterior.quando(),
                                    anterior.partidaId(),
                                    ids)
                            : new Lance(
                                    atleta.strip(),
                                    "CONVERTIDO".equals(resultado),
                                    datas.get(f.partidaId()),
                                    f.partidaId(),
                                    ids));
        }
        if (lances.isEmpty()) {
            return Metrica.semDado(BolaParada.SEM_PENALTIS);
        }
        if (lances.size() < minimoDePenaltis) {
            return Metrica.semDado("Só " + lances.size() + (lances.size() == 1 ? " cobrança" : " cobranças")
                    + " de pênalti do adversário nas fontes do clube; o relatório mostra a partir de "
                    + minimoDePenaltis);
        }
        List<Lance> recentes = lances.values().stream()
                .sorted(Comparator.comparing(Lance::quando).reversed())
                .toList();
        Map<String, List<Lance>> porCobrador = new LinkedHashMap<>();
        for (Lance l : recentes) {
            porCobrador
                    .computeIfAbsent(TextoDeBusca.normalizar(l.cobrador()), k -> new ArrayList<>())
                    .add(l);
        }
        List<BolaParada.CobradorDePenalti> cobradores = porCobrador.values().stream()
                .sorted(Comparator.comparingInt((List<Lance> l) -> l.size())
                        .reversed()
                        .thenComparing(l -> l.getFirst().quando(), Comparator.reverseOrder())
                        .thenComparing(l -> TextoDeBusca.normalizar(l.getFirst().cobrador())))
                .map(l -> new BolaParada.CobradorDePenalti(
                        l.getFirst().cobrador(),
                        l.size(),
                        (int) l.stream().filter(Lance::convertido).count(),
                        l.stream().flatMap(x -> x.fatos().stream()).toList()))
                .toList();
        List<Origem> origens = new ArrayList<>();
        recentes.stream().map(Lance::partidaId).distinct().map(Origem::partida).forEach(origens::add);
        recentes.stream().flatMap(l -> l.fatos().stream()).map(Origem::fato).forEach(origens::add);
        int convertidas = (int) recentes.stream().filter(Lance::convertido).count();
        return Metrica.de(new BolaParada.Penaltis(recentes.size(), convertidas, cobradores), origens);
    }

    private static JogoRecente jogo(Partida p, UUID adversario, Map<UUID, String> nomes) {
        boolean mandante = adversario.equals(p.mandanteId());
        UUID oponente = mandante ? p.visitanteId() : p.mandanteId();
        int pro = mandante ? p.placar().golsMandante() : p.placar().golsVisitante();
        int contra = mandante ? p.placar().golsVisitante() : p.placar().golsMandante();
        return new JogoRecente(
                p.id(), p.dataHora(), mandante, oponente, nomes.get(oponente), pro, contra, Resultado.de(pro, contra));
    }

    private static Metrica<Desempenho> desempenho(List<JogoRecente> jogos, String semDado, Entrada e) {
        return jogos.isEmpty() ? Metrica.semDado(semDado) : Metrica.de(Desempenho.de(jogos), origens(jogos, e));
    }

    /** A partida e os fatos de resultado que a alimentaram, na ordem dos jogos. */
    private static List<Origem> origens(List<JogoRecente> jogos, Entrada e) {
        List<Origem> origens = new ArrayList<>();
        for (JogoRecente j : jogos) {
            origens.add(Origem.partida(j.partidaId()));
            e.fatosDoResultado().getOrDefault(j.partidaId(), List.of()).stream()
                    .sorted()
                    .map(Origem::fato)
                    .forEach(origens::add);
        }
        return origens;
    }

    private static Metrica<Formacoes> formacoes(List<JogoRecente> recentes, List<FatoVerificado> fatos) {
        // Mais recente primeiro: no empate de citações, vence a citada por último.
        Map<String, List<UUID>> citacoes = new LinkedHashMap<>();
        Map<String, Instant> ultima = new LinkedHashMap<>();
        for (FatoVerificado f : porReferencia(fatos)) {
            if (!TATICOS.contains(f.tipo()) || !conta(f) || f.situacao() == SituacaoDoFato.CONTESTADO) {
                continue;
            }
            String formacao = formacao(f.valor().get("valor"));
            if (formacao != null) {
                citacoes.computeIfAbsent(formacao, k -> new ArrayList<>()).add(f.id());
                ultima.putIfAbsent(formacao, referencia(f));
            }
        }
        // A formação usada nos jogos recentes (T029) também é informação da fonte, e vale pela data do jogo.
        for (EscalacaoUsada u : usadasNosRecentes(recentes, fatos)) {
            if (u.formacao() != null) {
                citacoes.computeIfAbsent(u.formacao(), k -> new ArrayList<>()).add(u.fatoId());
                ultima.merge(u.formacao(), u.dataHora(), (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        if (citacoes.isEmpty()) {
            return Metrica.semDado(SEM_FORMACAO);
        }
        List<FormacaoCitada> ordem = citacoes.entrySet().stream()
                .map(c -> new FormacaoCitada(c.getKey(), c.getValue().size(), c.getValue()))
                .sorted(Comparator.comparingInt(FormacaoCitada::citacoes)
                        .reversed()
                        .thenComparing(c -> ultima.get(c.formacao()), Comparator.reverseOrder())
                        .thenComparing(FormacaoCitada::formacao))
                .toList();
        List<Origem> origens = ordem.stream()
                .flatMap(c -> c.fatos().stream())
                .map(Origem::fato)
                .toList();
        return Metrica.de(new Formacoes(ordem.getFirst(), ordem.subList(1, ordem.size())), origens);
    }

    /** "4-3-3" num texto como "deve manter o 4-3-3 com dois volantes"; nulo se não houver. */
    static String formacao(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = FORMACAO.matcher(texto.replaceAll("\\s*-\\s*", "-"));
        while (m.find()) {
            String candidata = m.group(1);
            int linha = candidata
                    .chars()
                    .filter(Character::isDigit)
                    .map(c -> c - '0')
                    .sum();
            if (linha == 10) { // dez jogadores de linha
                return candidata;
            }
        }
        return null;
    }

    static List<JogadorDoAdversario> jogadores(List<FatoVerificado> fatos) {
        Map<String, List<FatoVerificado>> porNome = new LinkedHashMap<>();
        for (FatoVerificado f : porReferencia(fatos)) {
            String atleta = f.valor().get("atleta");
            if (situacaoDe(f.tipo()) == null || atleta == null || atleta.isBlank() || !conta(f)) {
                continue;
            }
            porNome.computeIfAbsent(TextoDeBusca.normalizar(atleta), k -> new ArrayList<>())
                    .add(f);
        }
        return porNome.values().stream()
                .map(CalculoDoDossie::jogador)
                .sorted(Comparator.comparing((JogadorDoAdversario j) -> TextoDeBusca.normalizar(j.nome())))
                .toList();
    }

    private static JogadorDoAdversario jogador(List<FatoVerificado> fatos) {
        String nome = fatos.getFirst().valor().get("atleta").strip();
        List<FatoVerificado> validos = fatos.stream()
                .filter(f -> f.situacao() != SituacaoDoFato.CONTESTADO)
                .toList();
        Metrica<StatusDoJogador> status;
        if (validos.isEmpty()) {
            status = Metrica.semDado("Toda informação sobre o jogador foi contestada por fonte oficial");
        } else {
            FatoVerificado atual = validos.getFirst();
            if (atual.situacao() == SituacaoDoFato.EM_CONFLITO) {
                List<Origem> lados = validos.stream()
                        .filter(f -> f.situacao() == SituacaoDoFato.EM_CONFLITO)
                        .map(f -> Origem.fato(f.id()))
                        .toList();
                status = Metrica.de(
                        new StatusDoJogador(SituacaoDoJogador.INCERTO, SeloDoRelatorio.NAO_CONFIRMADO), lados);
            } else {
                status = Metrica.de(
                        new StatusDoJogador(
                                situacaoDe(atual.tipo()), SeloDoRelatorio.de(atual.confianca(), atual.situacao())),
                        List.of(Origem.fato(atual.id())));
            }
        }
        return new JogadorDoAdversario(
                nome,
                status,
                Metrica.semDado(SEM_MINUTOS),
                Metrica.semDado(SEM_GOLS),
                Metrica.semDado(SEM_CARTOES),
                Metrica.semDado(SEM_FORMA));
    }

    private static SituacaoDoJogador situacaoDe(TipoDeFato tipo) {
        return switch (tipo) {
            case LESAO_INFORMADA -> SituacaoDoJogador.LESIONADO;
            case SUSPENSAO -> SituacaoDoJogador.SUSPENSO;
            case RETORNO -> SituacaoDoJogador.DISPONIVEL;
            default -> null;
        };
    }

    /** Fato substituído por informação mais nova ou de fonte desativada não entra no dossiê. */
    static boolean conta(FatoVerificado f) {
        return !f.reavaliar() && f.situacao() != SituacaoDoFato.SUBSTITUIDO;
    }

    static List<FatoVerificado> porReferencia(List<FatoVerificado> fatos) {
        return fatos.stream()
                .sorted(Comparator.comparing(CalculoDoDossie::referencia)
                        .reversed()
                        .thenComparing(FatoVerificado::id))
                .toList();
    }

    /** Data de publicação da matéria, quando o fato veio de texto; senão, quando o fato entrou. */
    static Instant referencia(FatoVerificado f) {
        String publicado = f.valor().get("publicadoEm");
        if (publicado != null) {
            try {
                return Instant.parse(publicado);
            } catch (DateTimeParseException ex) {
                // data malformada: vale a do registro
            }
        }
        return f.registradoEm();
    }
}
