package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.CalculoDaEscalacaoProvavel.JogadorComCartoes;
import br.com.gestaofutebol.adversario.dominio.PlanoDoRelatorio.SecaoPlanejada;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Transforma o dossiê (T024), os selos dos fatos e o status do próprio elenco nos itens do relatório
 * (T025). Determinístico e sem LLM: os números entram já escritos, como o dossiê calculou. O que falta
 * vira frase de "sem dado", escrita aqui e nunca pelo LLM.
 *
 * <p>Selo de cada item: fato, o selo dele (T023); métrica de partidas, o mais fraco entre os selos das
 * partidas usadas; dado do próprio elenco, confirmado oficial (é o registro do clube).
 */
public final class MontagemDoRelatorio {

    static final String SEM_SUSPENSOS = "Suspensos do adversário: nenhuma fonte do clube informou suspensão.";
    static final String SEM_LESOES =
            "Lesões do adversário: nenhuma fonte do clube informou lesão, retorno ou dúvida de jogador.";

    private final DateTimeFormatter data;

    /** @param fuso das datas escritas nos itens (o do calendário do clube) */
    public MontagemDoRelatorio(ZoneId fuso) {
        this.data = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(Objects.requireNonNull(fuso, "fuso"));
    }

    /**
     * @param seloDosFatos selo atual de cada fato citado pelo dossiê
     * @param seloDasPartidas selo do resultado de cada partida usada (o melhor entre os fatos de resultado;
     *     partida sem fato, como o lançamento manual, é não confirmado)
     * @param escalacoes fatos de provável escalação e mudança tática que citaram a formação
     * @param elenco atletas do clube que não estão aptos ou estão pendurados
     * @param cartoes suspensos e pendurados do adversário pelos cartões (T029)
     * @param cruzamento seu elenco diante do adversário, já calculado (T030)
     */
    public record Entrada(
            DossieGerado dossie,
            Map<UUID, SeloDoRelatorio> seloDosFatos,
            Map<UUID, SeloDoRelatorio> seloDasPartidas,
            List<FatoDeEscalacao> escalacoes,
            List<AtletaDoClube> elenco,
            Metrica<List<JogadorComCartoes>> cartoes,
            Cruzamento cruzamento) {

        public Entrada {
            Objects.requireNonNull(cartoes, "cartoes");
            Objects.requireNonNull(cruzamento, "cruzamento");
            Objects.requireNonNull(dossie, "dossie");
            seloDosFatos = Map.copyOf(seloDosFatos);
            seloDasPartidas = Map.copyOf(seloDasPartidas);
            escalacoes = List.copyOf(escalacoes);
            elenco = List.copyOf(elenco);
        }
    }

    /** Fato que fala da escalação do adversário, com o texto curto que o fato já tem. */
    public record FatoDeEscalacao(UUID id, String descricao) {}

    public PlanoDoRelatorio montar(Entrada e) {
        DossieDoAdversario d = e.dossie().dossie();
        Map<SecaoDoRelatorio, Secao> secoes = new EnumMap<>(SecaoDoRelatorio.class);
        for (SecaoDoRelatorio s : SecaoDoRelatorio.values()) {
            secoes.put(s, new Secao(s));
        }
        List<AtletaDoClube> elenco = e.elenco().stream()
                .sorted(Comparator.comparing(AtletaDoClube::situacao).thenComparing(AtletaDoClube::nome))
                .toList();

        cartoes(secoes.get(SecaoDoRelatorio.CARTOES), d, elenco, e);
        lesoes(secoes.get(SecaoDoRelatorio.LESOES), d);
        escalacao(secoes.get(SecaoDoRelatorio.ESCALACAO), d, e);
        comoJoga(secoes.get(SecaoDoRelatorio.COMO_JOGA), d, e);
        bolaParada(secoes.get(SecaoDoRelatorio.BOLA_PARADA), d.bolaParada(), e);
        cruzamento(secoes.get(SecaoDoRelatorio.CRUZAMENTO), e.cruzamento());

        return new PlanoDoRelatorio(
                e.dossie(),
                secoes.values().stream()
                        .map(s -> new SecaoPlanejada(s.secao, s.itens, s.semDado))
                        .toList());
    }

    private static void cartoes(Secao s, DossieDoAdversario d, List<AtletaDoClube> elenco, Entrada e) {
        List<JogadorDoAdversario> suspensos = comSituacao(d, SituacaoDoJogador.SUSPENSO);
        suspensos.forEach(j -> s.jogador(j, "Adversário: " + j.nome() + " está suspenso."));
        List<JogadorComCartoes> contados = e.cartoes().temDado() ? e.cartoes().valor() : List.of();
        List<String> noticiados =
                suspensos.stream().map(JogadorDoAdversario::nome).toList();
        List<JogadorComCartoes> pelosCartoes = contados.stream()
                .filter(c -> c.cartoes().jogosDeSuspensao() > 0
                        && NomeDeJogador.achar(c.nome(), noticiados).isEmpty())
                .toList();
        pelosCartoes.forEach(
                c -> s.item("Adversário: " + c.nome() + " está suspenso por cartões.", c.selo(), c.origens()));
        if (suspensos.isEmpty() && pelosCartoes.isEmpty()) {
            s.semDado.add(SEM_SUSPENSOS);
        }
        if (e.cartoes().temDado()) {
            List<JogadorComCartoes> pendurados = contados.stream()
                    .filter(c -> c.cartoes().pendurado() && c.cartoes().jogosDeSuspensao() == 0)
                    .toList();
            pendurados.forEach(c -> s.item(
                    "Adversário: " + c.nome() + " está pendurado, com "
                            + contagem(c.cartoes().amarelosAcumulados(), "amarelo acumulado", "amarelos acumulados")
                            + ".",
                    c.selo(),
                    c.origens()));
            if (pendurados.isEmpty()) {
                s.item(
                        "Adversário: ninguém pendurado na competição.",
                        seloDosFatos(e.cartoes().origens(), e),
                        e.cartoes().origens());
            }
        } else {
            s.semDado.add("Pendurados do adversário: sem dado. " + e.cartoes().semDado() + ".");
        }
        elenco.stream()
                .filter(a -> a.situacao() == SituacaoNoElenco.SUSPENSO || a.situacao() == SituacaoNoElenco.PENDURADO)
                .forEach(s::atleta);
    }

    private static void lesoes(Secao s, DossieDoAdversario d) {
        int antes = s.itens.size();
        for (JogadorDoAdversario j : d.jogadores()) {
            if (!j.status().temDado()) {
                continue;
            }
            switch (j.status().valor().situacao()) {
                case LESIONADO -> s.jogador(j, "Adversário: " + j.nome() + " está lesionado.");
                case DISPONIVEL -> s.jogador(j, "Adversário: " + j.nome() + " voltou a ficar disponível.");
                case INCERTO ->
                    s.jogador(
                            j,
                            "Adversário: a situação de " + j.nome()
                                    + " é incerta: as fontes estão em conflito (dúvida para o jogo).");
                case SUSPENSO -> {
                    // vai em Cartões
                }
            }
        }
        if (s.itens.size() == antes) {
            s.semDado.add(SEM_LESOES);
        }
    }

    private static void escalacao(Secao s, DossieDoAdversario d, Entrada e) {
        Metrica<Formacoes> f = d.formacoes();
        if (f.temDado()) {
            StringBuilder texto = new StringBuilder("Formação mais citada pelas fontes: ")
                    .append(citada(f.valor().maisUsada()))
                    .append('.');
            if (!f.valor().variacoes().isEmpty()) {
                texto.append(" Variações: ")
                        .append(f.valor().variacoes().stream()
                                .map(MontagemDoRelatorio::citada)
                                .collect(Collectors.joining(", ")))
                        .append('.');
            }
            s.item(texto.toString(), seloDosFatos(f.origens(), e), f.origens());
            for (FatoDeEscalacao fato : e.escalacoes()) {
                s.item(
                        "Fonte sobre a escalação: " + fato.descricao(),
                        e.seloDosFatos().getOrDefault(fato.id(), SeloDoRelatorio.NAO_CONFIRMADO),
                        List.of(Origem.fato(fato.id())));
            }
        } else {
            s.semDado.add("Formação do adversário: sem dado. " + f.semDado() + ".");
        }
        Metrica<List<String>> usados = d.maisUtilizados();
        if (usados.temDado()) {
            long jogos = usados.origens().stream()
                    .filter(o -> o.tipo() == Origem.Tipo.PARTIDA)
                    .count();
            s.item(
                    "Mais escalados como titulares (" + contagem((int) jogos, "jogo recente", "jogos recentes")
                            + " com escalação): " + String.join(", ", usados.valor()) + ".",
                    seloDosFatos(usados.origens(), e),
                    usados.origens());
        } else {
            s.semDado.add("Titulares e reservas prováveis: sem dado. "
                    + d.maisUtilizados().semDado() + ".");
        }
    }

    private void comoJoga(Secao s, DossieDoAdversario d, Entrada e) {
        Metrica<List<JogoRecente>> forma = d.forma();
        if (forma.temDado()) {
            List<JogoRecente> jogos = forma.valor();
            String lista = jogos.stream().map(this::jogo).collect(Collectors.joining("; "));
            s.item(
                    "Últimos " + jogos.size() + " jogos, do mais recente: " + lista + ".",
                    seloDasPartidas(forma.origens(), e),
                    forma.origens());
        } else {
            s.semDado.add("Forma recente: sem dado. " + forma.semDado() + ".");
        }
        desempenho(s, "Na competição", d.geral(), e);
        desempenho(s, "Como mandante", d.comoMandante(), e);
        desempenho(s, "Como visitante", d.comoVisitante(), e);
    }

    private static void desempenho(Secao s, String rotulo, Metrica<Desempenho> m, Entrada e) {
        if (!m.temDado()) {
            s.semDado.add(rotulo + ": sem dado. " + m.semDado() + ".");
            return;
        }
        Desempenho n = m.valor();
        s.item(
                rotulo + ": " + contagem(n.jogos(), "jogo", "jogos") + ", "
                        + contagem(n.vitorias(), "vitória", "vitórias") + ", "
                        + contagem(n.empates(), "empate", "empates") + " e "
                        + contagem(n.derrotas(), "derrota", "derrotas") + "; "
                        + contagem(n.golsPro(), "gol pró", "gols pró") + " (" + decimal(n.mediaGolsPro())
                        + " por jogo) e " + n.golsContra() + " contra (" + decimal(n.mediaGolsContra())
                        + " por jogo).",
                seloDasPartidas(m.origens(), e),
                m.origens());
    }

    /** Pênaltis com os números do dossiê; falta e escanteio, por enquanto, só "sem dado" (T027). */
    private static void bolaParada(Secao s, BolaParada b, Entrada e) {
        Metrica<BolaParada.Penaltis> m = b.penaltis();
        if (m.temDado()) {
            BolaParada.Penaltis p = m.valor();
            s.item(
                    "Pênaltis do adversário na competição: " + contagem(p.cobrancas(), "cobrança", "cobranças") + ", "
                            + contagem(p.convertidas(), "convertida", "convertidas") + ".",
                    seloDosFatos(m.origens(), e),
                    m.origens());
            boolean primeiro = true;
            for (BolaParada.CobradorDePenalti c : p.cobradores()) {
                List<Origem> origens = c.fatos().stream().map(Origem::fato).toList();
                s.item(
                        (primeiro ? "Cobrador principal de pênalti: " : "Também cobrou pênalti: ") + c.nome() + ", "
                                + contagem(c.cobrancas(), "cobrança", "cobranças") + " e "
                                + contagem(c.convertidas(), "convertida", "convertidas") + ".",
                        seloDosFatos(origens, e),
                        origens);
                primeiro = false;
            }
        } else {
            s.semDado.add("Pênaltis: sem dado. " + m.semDado() + ".");
        }
        if (!b.faltas().temDado()) {
            s.semDado.add("Cobranças de falta: sem dado. " + b.faltas().semDado() + ".");
        }
        if (!b.escanteios().temDado()) {
            s.semDado.add("Escanteios: sem dado. " + b.escanteios().semDado() + ".");
        }
    }

    private static void cruzamento(Secao s, Cruzamento c) {
        c.itens().forEach(i -> s.item(i.tipo(), i.descricao(), i.selo(), i.origens()));
        s.semDado.addAll(c.semDado());
    }

    private static List<JogadorDoAdversario> comSituacao(DossieDoAdversario d, SituacaoDoJogador situacao) {
        return d.jogadores().stream()
                .filter(j -> j.status().temDado() && j.status().valor().situacao() == situacao)
                .toList();
    }

    private static String citada(FormacaoCitada c) {
        return c.formacao() + " (" + contagem(c.citacoes(), "citação", "citações") + ")";
    }

    private String jogo(JogoRecente j) {
        String letra = switch (j.resultado()) {
            case VITORIA -> "V";
            case EMPATE -> "E";
            case DERROTA -> "D";
        };
        String oponente = j.oponenteNome() == null ? "time não identificado" : j.oponenteNome();
        return letra + " " + j.golsPro() + " x " + j.golsContra() + " " + oponente + " ("
                + (j.mandante() ? "em casa" : "fora") + ", " + data.format(j.dataHora()) + ")";
    }

    private static String contagem(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    /** Como o dossiê calculou, com vírgula: "1,43". */
    static String decimal(BigDecimal valor) {
        return valor.toPlainString().replace('.', ',');
    }

    private static SeloDoRelatorio seloDosFatos(List<Origem> origens, Entrada e) {
        return Selos.maisFraco(origens.stream()
                .filter(o -> o.tipo() == Origem.Tipo.FATO)
                .map(o -> e.seloDosFatos().getOrDefault(o.id(), SeloDoRelatorio.NAO_CONFIRMADO))
                .toList());
    }

    private static SeloDoRelatorio seloDasPartidas(List<Origem> origens, Entrada e) {
        return Selos.maisFraco(origens.stream()
                .filter(o -> o.tipo() == Origem.Tipo.PARTIDA)
                .map(o -> e.seloDasPartidas().getOrDefault(o.id(), SeloDoRelatorio.NAO_CONFIRMADO))
                .toList());
    }

    /** Seção em montagem: ids curtos por seção (C1, L1, E1, J1, B1, X1). */
    private static final class Secao {

        private final SecaoDoRelatorio secao;
        private final List<ItemDoRelatorio> itens = new ArrayList<>();
        private final List<String> semDado = new ArrayList<>();

        Secao(SecaoDoRelatorio secao) {
            this.secao = secao;
        }

        void item(String descricao, SeloDoRelatorio selo, List<Origem> origens) {
            item(null, descricao, selo, origens);
        }

        void item(TipoDeItem tipo, String descricao, SeloDoRelatorio selo, List<Origem> origens) {
            String prefixo = switch (secao) {
                case CARTOES -> "C";
                case LESOES -> "L";
                case ESCALACAO -> "E";
                case COMO_JOGA -> "J";
                case BOLA_PARADA -> "B";
                case CRUZAMENTO -> "X";
            };
            itens.add(new ItemDoRelatorio(prefixo + (itens.size() + 1), secao, tipo, descricao, selo, origens));
        }

        void jogador(JogadorDoAdversario j, String descricao) {
            item(descricao, j.status().valor().selo(), j.status().origens());
        }

        void atleta(AtletaDoClube a) {
            item(
                    "Seu time: " + a.nome() + " " + a.situacao().frase() + ".",
                    SeloDoRelatorio.CONFIRMADO_OFICIAL,
                    List.of(Origem.atleta(a.id())));
        }
    }
}
