package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.fadiga.dominio.NivelDeFadiga;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Cruza o elenco do clube com o adversário (T030). Puro e sem LLM: cada risco, ponto de atenção ou
 * vantagem sai de um dado (status, fadiga, escalação, placares) e leva as origens dele. O que não pode ser
 * calculado vira "sem dado". Do próprio elenco só entram status, posição e nível de fadiga, nunca dado
 * clínico (ADR 0006).
 *
 * <p>Os números comparam médias de gols. Amostra menor que {@code minimoDeJogos} não é comparada, e
 * diferença menor que {@code diferencaDeGols} não vira item. Os dois valores são configuráveis e estão em
 * aberto com a comissão técnica (docs/04-ia-adversario.md).
 */
public final class CalculoDoCruzamento {

    static final String SEM_ELENCO = "Seu time: sem dado. Nenhum atleta ativo cadastrado no elenco.";
    static final String ELENCO_COMPLETO = "Seu time: nenhum atleta lesionado, em retorno, suspenso ou pendurado.";
    static final String SEM_FADIGA =
            "Fadiga do seu time: sem dado. Falta carga, minutos ou escalação dos jogos para" + " calcular.";
    static final String SEM_ESCALACAO_DO_CLUBE =
            "Confrontos diretos: sem dado. Salve a escalação do seu time para este jogo no campo tático.";

    /** O contrato do serviço de IA aceita até 100 itens por seção. */
    static final int MAXIMO_DE_ITENS = 100;

    private final int minimoDeJogos;
    private final BigDecimal diferencaDeGols;

    public CalculoDoCruzamento(int minimoDeJogos, BigDecimal diferencaDeGols) {
        if (minimoDeJogos < 1) {
            throw new IllegalArgumentException("a comparação precisa de pelo menos um jogo");
        }
        if (diferencaDeGols.signum() <= 0) {
            throw new IllegalArgumentException("a diferença de gols precisa ser maior que zero");
        }
        this.minimoDeJogos = minimoDeJogos;
        this.diferencaDeGols = diferencaDeGols;
    }

    /**
     * @param adversario dossiê do adversário (desempenho na competição)
     * @param clubeMandante o clube joga em casa
     * @param clubeNoMando desempenho do clube na competição no mando deste jogo
     * @param seloDasPartidas selo do resultado das partidas dos dois times; sem selo, não confirmado
     * @param escalacaoDoAdversario a provável (T029)
     * @param elenco atletas ativos do clube
     * @param fadigaSugerida as regras de fadiga em uso são a sugestão do sistema, não revisada
     * @param escalacao a que o clube salvou para este jogo; nula se ainda não há
     * @param jogosDoClube encerrados na competição antes deste, com a formação do oponente quando a fonte trouxe
     */
    public record Entrada(
            DossieDoAdversario adversario,
            boolean clubeMandante,
            Metrica<Desempenho> clubeNoMando,
            Map<UUID, SeloDoRelatorio> seloDasPartidas,
            EscalacaoProvavel escalacaoDoAdversario,
            List<Atleta> elenco,
            boolean fadigaSugerida,
            EscalacaoDoClube escalacao,
            List<JogoDoClube> jogosDoClube) {

        public Entrada {
            Objects.requireNonNull(adversario, "adversario");
            Objects.requireNonNull(clubeNoMando, "clubeNoMando");
            Objects.requireNonNull(escalacaoDoAdversario, "escalacaoDoAdversario");
            seloDasPartidas = Map.copyOf(seloDasPartidas);
            elenco = List.copyOf(elenco);
            jogosDoClube = List.copyOf(jogosDoClube);
        }
    }

    /**
     * Atleta ativo do clube.
     *
     * @param situacao nula quando está apto
     * @param fadiga nível na data do jogo
     */
    public record Atleta(UUID id, String nome, Posicao posicao, SituacaoNoElenco situacao, NivelDeFadiga fadiga) {

        boolean fora() {
            return situacao == SituacaoNoElenco.LESIONADO || situacao == SituacaoNoElenco.SUSPENSO;
        }
    }

    /** @param titulares do goleiro ao ataque, na ordem da formação */
    public record EscalacaoDoClube(String formacao, List<Titular> titulares) {

        public EscalacaoDoClube {
            titulares = List.copyOf(titulares);
        }
    }

    /** {@code x} da esquerda (0) à direita (100), {@code y} do próprio gol (0) ao do rival (100). */
    public record Titular(UUID atletaId, double x, double y) {}

    /**
     * Jogo encerrado do clube na competição.
     *
     * @param formacaoDoOponente nula quando a fonte não informou; {@code fatoDaFormacao} é de onde ela veio
     */
    public record JogoDoClube(
            UUID partidaId,
            int golsPro,
            int golsContra,
            String formacaoDoOponente,
            UUID fatoDaFormacao,
            SeloDoRelatorio seloDaFormacao) {}

    public Cruzamento calcular(Entrada e) {
        List<Cruzamento.Item> itens = new ArrayList<>();
        List<String> semDado = new ArrayList<>();
        elenco(e, itens, semDado);
        fadiga(e, itens, semDado);
        adversario(e, itens);
        confrontos(e, itens, semDado);
        desempenho(e, itens, semDado);
        historicoContraAFormacao(e, itens, semDado);
        return new Cruzamento(
                itens.stream()
                        .sorted(Comparator.comparing(Cruzamento.Item::tipo))
                        .limit(MAXIMO_DE_ITENS)
                        .toList(),
                semDado);
    }

    // --- disponibilidade ---------------------------------------------------------------------------------

    private static void elenco(Entrada e, List<Cruzamento.Item> itens, List<String> semDado) {
        if (e.elenco().isEmpty()) {
            semDado.add(SEM_ELENCO);
            return;
        }
        List<Atleta> comSituacao = e.elenco().stream()
                .filter(a -> a.situacao() != null)
                .sorted(Comparator.comparing(Atleta::situacao).thenComparing(Atleta::nome))
                .toList();
        if (comSituacao.isEmpty()) {
            itens.add(doClube(
                    TipoDeItem.VANTAGEM,
                    ELENCO_COMPLETO,
                    e.elenco().stream().map(a -> Origem.atleta(a.id())).toList()));
        }
        for (Atleta a : comSituacao) {
            String frase = "Seu time: " + comPosicao(a) + " " + a.situacao().frase() + ".";
            if (a.fora()) {
                long outros = e.elenco().stream()
                        .filter(o -> o.posicao() == a.posicao() && !o.fora())
                        .count();
                frase += outros == 0
                        ? " Nenhum outro atleta da posição está disponível."
                        : " Outros disponíveis na posição: " + outros + ".";
            }
            itens.add(doClube(a.fora() ? TipoDeItem.RISCO : TipoDeItem.ATENCAO, frase, List.of(Origem.atleta(a.id()))));
        }
    }

    private static void fadiga(Entrada e, List<Cruzamento.Item> itens, List<String> semDado) {
        // Quem está fora não joga: a fadiga dele não muda nada neste jogo.
        List<Atleta> disponiveis = e.elenco().stream()
                .filter(a -> !a.fora())
                .sorted(Comparator.comparing(Atleta::nome))
                .toList();
        if (disponiveis.isEmpty()) {
            return;
        }
        if (disponiveis.stream().allMatch(a -> a.fadiga() == NivelDeFadiga.NAO_CALCULADO)) {
            semDado.add(SEM_FADIGA);
            return;
        }
        String regras = e.fadigaSugerida()
                ? " (regras sugeridas pelo sistema, ainda não revisadas pela preparação física)"
                : "";
        // Um item por nível, com todos os atletas: numa semana de três jogos, um por atleta esconderia o resto.
        comFadiga(disponiveis, NivelDeFadiga.ALTA, TipoDeItem.RISCO, "Fadiga alta", regras, itens);
        comFadiga(disponiveis, NivelDeFadiga.MEDIA, TipoDeItem.ATENCAO, "Fadiga média", regras, itens);
        long semCalculo = disponiveis.stream()
                .filter(a -> a.fadiga() == NivelDeFadiga.NAO_CALCULADO)
                .count();
        if (semCalculo > 0) {
            semDado.add("Fadiga sem cálculo por falta de dado, em atletas disponíveis: " + semCalculo + ".");
        }
    }

    private static void comFadiga(
            List<Atleta> disponiveis,
            NivelDeFadiga nivel,
            TipoDeItem tipo,
            String rotulo,
            String regras,
            List<Cruzamento.Item> itens) {
        List<Atleta> atletas =
                disponiveis.stream().filter(a -> a.fadiga() == nivel).toList();
        if (atletas.isEmpty()) {
            return;
        }
        itens.add(doClube(
                tipo,
                rotulo + " para o jogo: "
                        + atletas.stream().map(CalculoDoCruzamento::comPosicao).collect(Collectors.joining(", "))
                        + regras + ".",
                atletas.stream().map(a -> Origem.atleta(a.id())).toList()));
    }

    private static void adversario(Entrada e, List<Cruzamento.Item> itens) {
        EscalacaoProvavel a = e.escalacaoDoAdversario();
        for (EscalacaoProvavel.JogadorFora f : a.fora()) {
            if (f.titularNoUltimoJogo()) {
                itens.add(new Cruzamento.Item(
                        TipoDeItem.VANTAGEM,
                        "Adversário sem " + f.nome() + ", titular no último jogo: está "
                                + (f.status() == StatusProvavel.LESIONADO ? "lesionado" : "suspenso") + ".",
                        f.selo(),
                        f.origens()));
            }
        }
        for (EscalacaoProvavel.JogadorProvavel j : a.titulares()) {
            if (j.nome() == null || j.status() == null) {
                continue;
            }
            String frase = switch (j.status()) {
                case PENDURADO -> "está pendurado";
                case INCERTO -> "é dúvida para o jogo";
                default -> null;
            };
            if (frase != null) {
                itens.add(new Cruzamento.Item(
                        TipoDeItem.ATENCAO,
                        "Adversário: " + j.nome() + ", titular provável, " + frase + ".",
                        Selos.maisFraco(Stream.of(j.selo(), j.seloDoStatus())
                                .filter(Objects::nonNull)
                                .toList()),
                        Stream.concat(j.origens().stream(), j.cartoes().origens().stream())
                                .distinct()
                                .toList()));
            }
        }
    }

    // --- confrontos diretos ------------------------------------------------------------------------------

    /** Titular do clube com o lugar no campo e o setor em que joga. */
    private record NoCampo(Atleta atleta, Titular lugar, LinhaDoCampo linha) {}

    private static void confrontos(Entrada e, List<Cruzamento.Item> itens, List<String> semDado) {
        EscalacaoProvavel rival = e.escalacaoDoAdversario();
        if (e.escalacao() == null) {
            semDado.add(SEM_ESCALACAO_DO_CLUBE);
            return;
        }
        Map<UUID, Atleta> porId = e.elenco().stream().collect(Collectors.toMap(Atleta::id, Function.identity()));
        List<DesenhoDaFormacao.Lugar> lugares =
                DesenhoDaFormacao.lugares(e.escalacao().formacao());
        List<NoCampo> nossos = new ArrayList<>();
        for (int i = 0; i < e.escalacao().titulares().size(); i++) {
            Titular t = e.escalacao().titulares().get(i);
            Atleta a = porId.get(t.atletaId());
            if (a == null) {
                continue;
            }
            if (a.fora()) {
                itens.add(doClube(
                        TipoDeItem.RISCO,
                        "Escalação do seu time: " + comPosicao(a) + " está entre os titulares, mas "
                                + a.situacao().frase() + ".",
                        List.of(Origem.atleta(a.id()))));
            }
            if (i < lugares.size()) {
                nossos.add(new NoCampo(a, t, lugares.get(i).linha()));
            }
        }
        if (!rival.temDado()) {
            semDado.add("Confrontos diretos: sem dado. " + semPonto(rival.semDado()) + ".");
            return;
        }
        if (rival.formacao() == null || nossos.isEmpty()) {
            semDado.add("Confrontos diretos: sem dado. Sem a formação dos dois times, não há como saber quem"
                    + " enfrenta quem.");
            return;
        }
        meioCampo(e, itens);
        for (EscalacaoProvavel.JogadorProvavel j : rival.titulares()) {
            if (j.substitui() == null) {
                continue;
            }
            maisPerto(nossos.stream().filter(n -> seEnfrentam(n.linha(), j.posicao())), n -> distancia(n, j))
                    .filter(n -> !n.atleta().fora())
                    .ifPresent(n -> itens.add(confronto(
                            TipoDeItem.VANTAGEM,
                            n,
                            n.atleta().nome() + " enfrenta "
                                    + (j.nome() == null
                                            ? "a vaga deixada por " + j.substitui() + ", sem substituto conhecido"
                                            : j.nome() + ", que entra no lugar de " + j.substitui()),
                            j)));
        }
        for (NoCampo n : nossos) {
            Atleta a = n.atleta();
            boolean alta = a.fadiga() == NivelDeFadiga.ALTA;
            if (a.fora() || (!alta && a.situacao() == null)) {
                continue;
            }
            List<String> motivos = new ArrayList<>();
            if (alta) {
                motivos.add("com fadiga alta");
            }
            if (a.situacao() == SituacaoNoElenco.EM_RETORNO) {
                motivos.add("em retorno de lesão");
            }
            if (a.situacao() == SituacaoNoElenco.PENDURADO) {
                motivos.add("pendurado");
            }
            maisPerto(
                            rival.titulares().stream()
                                    .filter(j -> j.nome() != null && seEnfrentam(n.linha(), j.posicao())),
                            j -> distancia(n, j))
                    .ifPresent(j -> itens.add(confronto(
                            alta ? TipoDeItem.RISCO : TipoDeItem.ATENCAO,
                            n,
                            a.nome() + ", " + String.join(" e ", motivos) + ", enfrenta " + j.nome(),
                            j)));
        }
    }

    private static void meioCampo(Entrada e, List<Cruzamento.Item> itens) {
        String nossa = e.escalacao().formacao();
        String dele = e.escalacaoDoAdversario().formacao();
        int nosso = noMeio(nossa);
        int rival = noMeio(dele);
        if (nosso == 0 || rival == 0 || nosso == rival) {
            return;
        }
        itens.add(new Cruzamento.Item(
                nosso > rival ? TipoDeItem.VANTAGEM : TipoDeItem.RISCO,
                "Número de jogadores no meio-campo: " + nosso + " do seu time (" + nossa + ") e " + rival
                        + " do adversário (" + dele + ", formação provável).",
                seloDaEscalacao(e.escalacaoDoAdversario()),
                e.escalacaoDoAdversario().origens()));
    }

    private static int noMeio(String formacao) {
        return (int) DesenhoDaFormacao.lugares(formacao).stream()
                .filter(l -> l.linha() == LinhaDoCampo.MEIO)
                .count();
    }

    private static Cruzamento.Item confronto(
            TipoDeItem tipo, NoCampo n, String frase, EscalacaoProvavel.JogadorProvavel j) {
        String lado = n.lugar().x() < 100 / 3.0
                ? "pelo lado esquerdo"
                : n.lugar().x() > 200 / 3.0 ? "pelo lado direito" : "pela faixa central";
        String setor = switch (n.linha()) {
            case DEFESA -> "na sua defesa";
            case MEIO -> "no meio-campo";
            case ATAQUE -> "no seu ataque";
            case GOLEIRO -> "no gol";
        };
        return new Cruzamento.Item(
                tipo,
                "Confronto direto " + setor + ", " + lado + ": " + frase + ".",
                j.selo(),
                Stream.concat(Stream.of(Origem.atleta(n.atleta().id())), j.origens().stream())
                        .distinct()
                        .toList());
    }

    /** Defesa de um contra ataque do outro, e meio contra meio. */
    private static boolean seEnfrentam(LinhaDoCampo nossa, LinhaDoCampo dele) {
        return switch (nossa) {
            case DEFESA -> dele == LinhaDoCampo.ATAQUE;
            case MEIO -> dele == LinhaDoCampo.MEIO;
            case ATAQUE -> dele == LinhaDoCampo.DEFESA;
            case GOLEIRO -> false;
        };
    }

    /** No mesmo campo: o adversário ataca no sentido contrário, então o lugar dele é espelhado. */
    private static double distancia(NoCampo n, EscalacaoProvavel.JogadorProvavel j) {
        if (j.x() == null || j.y() == null) {
            return Double.MAX_VALUE;
        }
        return Math.hypot(n.lugar().x() - (100 - j.x()), n.lugar().y() - (100 - j.y()));
    }

    private static <T> Optional<T> maisPerto(Stream<T> candidatos, java.util.function.ToDoubleFunction<T> distancia) {
        return candidatos
                .filter(c -> distancia.applyAsDouble(c) < Double.MAX_VALUE)
                .min(Comparator.comparingDouble(distancia));
    }

    private static SeloDoRelatorio seloDaEscalacao(EscalacaoProvavel a) {
        return Selos.maisFraco(a.titulares().stream()
                .map(EscalacaoProvavel.JogadorProvavel::selo)
                .toList());
    }

    // --- números -----------------------------------------------------------------------------------------

    private void desempenho(Entrada e, List<Cruzamento.Item> itens, List<String> semDado) {
        Metrica<Desempenho> nosso = e.clubeNoMando();
        Metrica<Desempenho> dele = e.clubeMandante()
                ? e.adversario().comoVisitante()
                : e.adversario().comoMandante();
        String mandoNosso = e.clubeMandante() ? "mandante" : "visitante";
        String mandoDele = e.clubeMandante() ? "visitante" : "mandante";
        int jogosNossos = nosso.temDado() ? nosso.valor().jogos() : 0;
        int jogosDele = dele.temDado() ? dele.valor().jogos() : 0;

        if (jogosNossos >= minimoDeJogos && jogosDele >= minimoDeJogos) {
            Desempenho n = nosso.valor();
            Desempenho d = dele.valor();
            List<Origem> origens = Stream.concat(nosso.origens().stream(), dele.origens().stream())
                    .distinct()
                    .toList();
            compararComOSeu(
                    e,
                    itens,
                    "Gols marcados por jogo",
                    n.mediaGolsPro(),
                    d.mediaGolsPro(),
                    true,
                    amostra(mandoNosso, jogosNossos),
                    amostra(mandoDele, jogosDele),
                    origens);
            compararComOSeu(
                    e,
                    itens,
                    "Gols sofridos por jogo",
                    n.mediaGolsContra(),
                    d.mediaGolsContra(),
                    false,
                    amostra(mandoNosso, jogosNossos),
                    amostra(mandoDele, jogosDele),
                    origens);
        } else {
            semDado.add("Comparação de gols entre os dois times: sem dado. Cada um precisa de pelo menos "
                    + minimoDeJogos + " jogos no mando deste jogo (seu time como " + mandoNosso + ": " + jogosNossos
                    + "; adversário como " + mandoDele + ": " + jogosDele + ").");
        }

        Metrica<Desempenho> geral = e.adversario().geral();
        // Se todos os jogos foram no mesmo mando, a média do mando é a própria média geral.
        if (jogosDele < minimoDeJogos || !geral.temDado() || geral.valor().jogos() == jogosDele) {
            return;
        }
        noMandoDiantedoGeral(
                e,
                itens,
                "Adversário sofre como " + mandoDele,
                dele.valor().mediaGolsContra(),
                geral.valor().mediaGolsContra(),
                true,
                jogosDele,
                geral.origens());
        noMandoDiantedoGeral(
                e,
                itens,
                "Adversário marca como " + mandoDele,
                dele.valor().mediaGolsPro(),
                geral.valor().mediaGolsPro(),
                false,
                jogosDele,
                geral.origens());
    }

    private void compararComOSeu(
            Entrada e,
            List<Cruzamento.Item> itens,
            String assunto,
            BigDecimal nosso,
            BigDecimal dele,
            boolean maiorEMelhor,
            String amostraNossa,
            String amostraDele,
            List<Origem> origens) {
        if (nosso.subtract(dele).abs().compareTo(diferencaDeGols) < 0) {
            return;
        }
        boolean vantagem = (nosso.compareTo(dele) > 0) == maiorEMelhor;
        itens.add(new Cruzamento.Item(
                vantagem ? TipoDeItem.VANTAGEM : TipoDeItem.RISCO,
                assunto + ": seu time, " + MontagemDoRelatorio.decimal(nosso) + " " + amostraNossa + "; adversário, "
                        + MontagemDoRelatorio.decimal(dele) + " " + amostraDele + ".",
                seloDasPartidas(origens, e),
                origens));
    }

    private void noMandoDiantedoGeral(
            Entrada e,
            List<Cruzamento.Item> itens,
            String assunto,
            BigDecimal noMando,
            BigDecimal noGeral,
            boolean maiorEVantagem,
            int jogos,
            List<Origem> origens) {
        if (noMando.subtract(noGeral).abs().compareTo(diferencaDeGols) < 0) {
            return;
        }
        boolean maior = noMando.compareTo(noGeral) > 0;
        itens.add(new Cruzamento.Item(
                maior == maiorEVantagem ? TipoDeItem.VANTAGEM : TipoDeItem.RISCO,
                assunto + ": " + MontagemDoRelatorio.decimal(noMando) + " gols por jogo em " + jogos(jogos) + ", "
                        + (maior ? "acima" : "abaixo") + " da média geral dele na competição ("
                        + MontagemDoRelatorio.decimal(noGeral) + ").",
                seloDasPartidas(origens, e),
                origens));
    }

    private void historicoContraAFormacao(Entrada e, List<Cruzamento.Item> itens, List<String> semDado) {
        String formacao = e.escalacaoDoAdversario().formacao();
        String assunto = "Seu time contra a formação do adversário";
        if (formacao == null) {
            semDado.add(assunto + ": sem dado. A formação provável dele não é conhecida.");
            return;
        }
        List<JogoDoClube> jogos = e.jogosDoClube().stream()
                .filter(j -> formacao.equals(j.formacaoDoOponente()))
                .toList();
        if (jogos.size() < minimoDeJogos) {
            semDado.add(assunto + " (" + formacao + "): sem dado. São precisos pelo menos " + minimoDeJogos
                    + " jogos contra ela com escalação na fonte; há " + jogos.size() + ".");
            return;
        }
        int v = 0, d = 0, pro = 0, contra = 0;
        List<Origem> origens = new ArrayList<>(e.escalacaoDoAdversario().origens());
        List<Origem> dosJogos = new ArrayList<>();
        List<SeloDoRelatorio> selos = new ArrayList<>(List.of(seloDaEscalacao(e.escalacaoDoAdversario())));
        for (JogoDoClube j : jogos) {
            v += j.golsPro() > j.golsContra() ? 1 : 0;
            d += j.golsPro() < j.golsContra() ? 1 : 0;
            pro += j.golsPro();
            contra += j.golsContra();
            dosJogos.add(Origem.partida(j.partidaId()));
            dosJogos.add(Origem.fato(j.fatoDaFormacao()));
            selos.add(j.seloDaFormacao());
        }
        selos.add(seloDasPartidas(dosJogos, e));
        origens.addAll(dosJogos);
        int empates = jogos.size() - v - d;
        itens.add(new Cruzamento.Item(
                v > d ? TipoDeItem.VANTAGEM : v < d ? TipoDeItem.RISCO : TipoDeItem.ATENCAO,
                assunto + " (" + formacao + ", provável): " + jogos(jogos.size()) + ", " + v
                        + (v == 1 ? " vitória, " : " vitórias, ") + empates
                        + (empates == 1 ? " empate e " : " empates e ")
                        + d + (d == 1 ? " derrota" : " derrotas") + "; " + pro
                        + (pro == 1 ? " gol pró e " : " gols pró e ")
                        + contra + " contra.",
                Selos.maisFraco(selos),
                origens.stream().distinct().toList()));
    }

    private static SeloDoRelatorio seloDasPartidas(List<Origem> origens, Entrada e) {
        Set<SeloDoRelatorio> selos = new HashSet<>();
        origens.stream()
                .filter(o -> o.tipo() == Origem.Tipo.PARTIDA)
                .forEach(o -> selos.add(e.seloDasPartidas().getOrDefault(o.id(), SeloDoRelatorio.NAO_CONFIRMADO)));
        return Selos.maisFraco(selos);
    }

    private static Cruzamento.Item doClube(TipoDeItem tipo, String descricao, List<Origem> origens) {
        return new Cruzamento.Item(tipo, descricao, SeloDoRelatorio.CONFIRMADO_OFICIAL, origens);
    }

    private static String amostra(String mando, int jogos) {
        return "como " + mando + " (" + jogos(jogos) + ")";
    }

    private static String jogos(int n) {
        return n + (n == 1 ? " jogo" : " jogos");
    }

    private static String semPonto(String frase) {
        return frase.endsWith(".") ? frase.substring(0, frase.length() - 1) : frase;
    }

    private static String comPosicao(Atleta a) {
        return a.nome() + " ("
                + switch (a.posicao()) {
                    case GOLEIRO -> "goleiro";
                    case LATERAL_DIREITO -> "lateral direito";
                    case LATERAL_ESQUERDO -> "lateral esquerdo";
                    case ZAGUEIRO -> "zagueiro";
                    case VOLANTE -> "volante";
                    case MEIO_CAMPO -> "meio-campo";
                    case MEIA_ATACANTE -> "meia-atacante";
                    case PONTA_ESQUERDA -> "ponta esquerda";
                    case PONTA_DIREITA -> "ponta direita";
                    case CENTROAVANTE -> "centroavante";
                }
                + ")";
    }
}
