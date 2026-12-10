package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.Base;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.JogadorFora;
import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavel.JogadorProvavel;
import br.com.gestaofutebol.calendario.dominio.Partida;
import br.com.gestaofutebol.calendario.dominio.RegulamentoDisciplinar;
import br.com.gestaofutebol.calendario.dominio.SituacaoPartida;
import br.com.gestaofutebol.disciplina.dominio.CalculadoraDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.Cartao;
import br.com.gestaofutebol.disciplina.dominio.EstadoDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.JogoDoClube;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinar;
import br.com.gestaofutebol.disciplina.dominio.TipoCartao;
import br.com.gestaofutebol.verificacao.dominio.FatoVerificado;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import br.com.gestaofutebol.verificacao.dominio.SituacaoDoFato;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Monta a escalação provável do adversário (T029) com os fatos verificados. Determinístico e sem palpite:
 *
 * <ol>
 *   <li>Se a fonte já publicou a escalação do próprio jogo, é ela.
 *   <li>Senão, a provável escalação completa (11 nomes) que uma fonte informou depois do último jogo do
 *       adversário: a oficial primeiro, depois a mais recente.
 *   <li>Senão, o histórico de uso: a última escalação na formação mais usada nos últimos {@code
 *       jogosDeHistorico} jogos com escalação.
 *   <li>Sem nada disso, "sem dado".
 * </ol>
 *
 * <p>Quem está lesionado ou suspenso sai, e entra quem mais foi titular na mesma posição nesses jogos. Sem
 * ninguém, a vaga fica em aberto. Lesão noticiada antes de um jogo em que ele foi relacionado não vale mais;
 * suspensão noticiada antes do último jogo vira "incerto". Cartões acumulados só saem quando as fontes
 * cobriram todos os jogos do adversário na competição.
 */
public final class CalculoDaEscalacaoProvavel {

    public static final String SEM_ESCALACAO =
            "Nenhuma fonte do clube trouxe a escalação usada nos jogos do adversário nem uma provável completa";
    static final String SEM_JOGOS = "Nenhum jogo encerrado do adversário na competição até a data";

    private static final Set<TipoDeFato> DE_TEXTO = Set.of(
            TipoDeFato.LESAO_INFORMADA,
            TipoDeFato.SUSPENSAO,
            TipoDeFato.RETORNO,
            TipoDeFato.PROVAVEL_ESCALACAO,
            TipoDeFato.MUDANCA_TATICA);

    /**
     * @param partidasDoAdversario partidas do adversário na competição, em qualquer situação
     * @param numeroDaRodada por partida
     * @param fatosDoTime fatos que citam o adversário
     */
    public record Entrada(
            Partida partida,
            UUID adversarioId,
            String adversarioNome,
            RegulamentoDisciplinar regulamento,
            List<Partida> partidasDoAdversario,
            Map<UUID, Integer> numeroDaRodada,
            List<FatoVerificado> fatosDoTime) {}

    private final int jogosDeHistorico;
    private final CalculadoraDisciplinar disciplina = new CalculadoraDisciplinar();

    public CalculoDaEscalacaoProvavel(int jogosDeHistorico) {
        if (jogosDeHistorico < 1) {
            throw new IllegalArgumentException("o histórico precisa de pelo menos um jogo");
        }
        this.jogosDeHistorico = jogosDeHistorico;
    }

    public EscalacaoProvavel calcular(Entrada e) {
        Objects.requireNonNull(e, "entrada");
        return new Execucao(e).calcular();
    }

    /** Suspenso ou pendurado do adversário pela conta de cartões da competição. */
    public record JogadorComCartoes(
            String nome, CartoesDoJogador cartoes, SeloDoRelatorio selo, List<Origem> origens) {}

    /**
     * Quem está suspenso ou pendurado pelos cartões, para o relatório dizer o mesmo que o campo. Lista vazia
     * quer dizer que ninguém está; "sem dado", que as fontes não cobriram todos os jogos.
     */
    public Metrica<List<JogadorComCartoes>> cartoes(Entrada e) {
        return new Execucao(Objects.requireNonNull(e, "entrada")).comCartoes();
    }

    /** Situação de um jogador segundo as fontes; {@code quando} é nulo se veio da conta de cartões. */
    private record Situacao(
            String nome,
            StatusProvavel status,
            SeloDoRelatorio selo,
            List<Origem> origens,
            Instant quando,
            String observacao) {}

    /** Provável escalação escrita por uma fonte. */
    private record Citacao(FatoVerificado fato, Instant quando, SeloDoRelatorio selo, LeituraDeEscalacao leitura) {}

    /** Titular antes de sair do papel: nome, posição e de onde veio. */
    private record Uso(String nome, LinhaDoCampo posicao, int vezes, List<Origem> origens) {}

    private final class Execucao {

        private final Entrada e;
        private final Instant inicio;
        private final List<FatoVerificado> fatos;
        private final List<Partida> jogos;
        private final List<EscalacaoUsada> usadas;
        private final List<EscalacaoUsada> recentes;
        private final List<Citacao> citacoes;
        private final List<Uso> usos;
        private final Map<String, CartoesDoJogador> cartoes = new LinkedHashMap<>();
        private final Map<String, List<FatoVerificado>> fatosDeCartao = new LinkedHashMap<>();
        private final String semCartoes;
        private final List<Situacao> situacoes;

        Execucao(Entrada e) {
            this.e = e;
            this.inicio = e.partida().dataHora();
            // Matéria publicada depois do início do jogo não serve para prever a escalação dele.
            this.fatos = e.fatosDoTime().stream()
                    .filter(f -> !DE_TEXTO.contains(f.tipo())
                            || !CalculoDoDossie.referencia(f).isAfter(inicio))
                    .toList();
            this.jogos = e.partidasDoAdversario().stream()
                    .filter(p -> p.situacao() == SituacaoPartida.ENCERRADA
                            && p.dataHora().isBefore(inicio)
                            && !p.id().equals(e.partida().id())
                            && p.competicaoId().equals(e.partida().competicaoId()))
                    .sorted(Comparator.comparing(Partida::dataHora).thenComparing(Partida::id))
                    .toList();
            Map<UUID, Instant> datas = jogos.stream().collect(Collectors.toMap(Partida::id, Partida::dataHora));
            this.usadas = CalculoDoDossie.escalacoesUsadas(fatos, datas::get);
            this.recentes = usadas.subList(0, Math.min(jogosDeHistorico, usadas.size()));
            this.citacoes = citacoes();
            this.usos = usos();
            this.semCartoes = contarCartoes();
            this.situacoes = situacoes();
        }

        EscalacaoProvavel calcular() {
            Optional<EscalacaoUsada> doJogo =
                    CalculoDoDossie.escalacoesUsadas(
                                    fatos, id -> id.equals(e.partida().id()) ? inicio : null)
                            .stream()
                            .findFirst();
            if (doJogo.isPresent()) {
                return doJogo(doJogo.get());
            }
            Optional<Citacao> completa = citacoes.stream()
                    .filter(c -> c.leitura().completa())
                    .min(Comparator.comparing((Citacao c) -> c.selo() != SeloDoRelatorio.CONFIRMADO_OFICIAL)
                            .thenComparing(Citacao::quando, Comparator.reverseOrder())
                            .thenComparing(c -> c.fato().id()));
            if (completa.isPresent()) {
                return dasFontes(completa.get());
            }
            return usadas.isEmpty() ? semDado() : doHistorico();
        }

        // --- de onde saem os 11 --------------------------------------------------------------------------

        private EscalacaoProvavel doJogo(EscalacaoUsada u) {
            List<Origem> origem = List.of(Origem.fato(u.fatoId()));
            List<DesenhoDaFormacao.Lugar> lugares = DesenhoDaFormacao.lugares(u.formacao());
            List<JogadorProvavel> titulares = new ArrayList<>();
            for (int i = 0; i < u.titulares().size(); i++) {
                var t = u.titulares().get(i);
                titulares.add(jogador(t.nome(), t.posicao(), lugar(lugares, i), u.selo(), null, null, null, origem));
            }
            List<JogadorProvavel> reservas = u.reservas().stream()
                    .map(n -> jogador(n, posicaoDe(n), null, u.selo(), null, null, null, origem))
                    .toList();
            return montar(Base.JOGO, u.formacao(), titulares, reservas, origem);
        }

        private EscalacaoProvavel dasFontes(Citacao c) {
            String formacao = c.leitura().formacaoPara(formacaoMaisUsada());
            List<DesenhoDaFormacao.Lugar> lugares = DesenhoDaFormacao.lugares(formacao);
            List<Uso> base = new ArrayList<>();
            for (int i = 0; i < c.leitura().nomes().size(); i++) {
                String nome = c.leitura().nomes().get(i);
                LinhaDoCampo posicao =
                        lugares.isEmpty() ? posicaoDe(nome) : lugares.get(i).linha();
                base.add(new Uso(nome, posicao, 0, List.of(Origem.fato(c.fato().id()))));
            }
            // A fonte já sabia das baixas até publicar: só sai quem teve notícia depois.
            return comBaixas(
                    Base.FONTES,
                    formacao,
                    lugares,
                    base,
                    s -> s.quando() != null && s.quando().isAfter(c.quando()));
        }

        private EscalacaoProvavel doHistorico() {
            String maisUsada = formacaoMaisUsada();
            EscalacaoUsada u = recentes.stream()
                    .filter(x -> maisUsada == null || maisUsada.equals(x.formacao()))
                    .findFirst()
                    .orElse(recentes.getFirst());
            List<Origem> origem = List.of(Origem.partida(u.partidaId()), Origem.fato(u.fatoId()));
            List<Uso> base = u.titulares().stream()
                    .map(t -> new Uso(t.nome(), t.posicao(), 0, origem))
                    .toList();
            return comBaixas(Base.HISTORICO, u.formacao(), DesenhoDaFormacao.lugares(u.formacao()), base, s -> true);
        }

        /** Tira quem está fora (e {@code vale} confirma) e põe no lugar quem mais jogou na posição. */
        private EscalacaoProvavel comBaixas(
                Base de,
                String formacao,
                List<DesenhoDaFormacao.Lugar> lugares,
                List<Uso> base,
                java.util.function.Predicate<Situacao> vale) {
            List<String> escalados =
                    new ArrayList<>(base.stream().map(Uso::nome).toList());
            List<JogadorProvavel> titulares = new ArrayList<>();
            for (int i = 0; i < base.size(); i++) {
                Uso t = base.get(i);
                var lugar = lugar(lugares, i);
                Situacao s = situacaoDe(t.nome());
                if (s == null || !s.status().fora() || !vale.test(s)) {
                    titulares.add(provavel(t, lugar, s, null, null));
                    continue;
                }
                String motivo =
                        t.nome() + " está " + (s.status() == StatusProvavel.LESIONADO ? "lesionado" : "suspenso");
                Optional<Uso> substituto = usos.stream()
                        .filter(u -> t.posicao() != null && u.posicao() == t.posicao())
                        .filter(u -> NomeDeJogador.achar(u.nome(), escalados).isEmpty())
                        .filter(u -> Optional.ofNullable(situacaoDe(u.nome()))
                                .map(x -> !x.status().fora())
                                .orElse(true))
                        .findFirst();
                if (substituto.isPresent()) {
                    escalados.add(substituto.get().nome());
                    List<Origem> origens = new ArrayList<>(substituto.get().origens());
                    origens.addAll(s.origens());
                    titulares.add(provavel(
                            new Uso(substituto.get().nome(), t.posicao(), 0, origens),
                            lugar,
                            situacaoDe(substituto.get().nome()),
                            motivo + "; quem mais foi titular na posição",
                            t.nome()));
                } else {
                    titulares.add(new JogadorProvavel(
                            null,
                            t.posicao(),
                            lugar == null ? null : lugar.x(),
                            lugar == null ? null : lugar.y(),
                            SeloDoRelatorio.NAO_CONFIRMADO,
                            null,
                            null,
                            Metrica.semDado("Vaga em aberto"),
                            0,
                            recentes.size(),
                            motivo + "; sem dado de quem entra",
                            t.nome(),
                            s.origens()));
                }
            }
            List<Origem> origens = titulares.stream()
                    .flatMap(j -> j.origens().stream())
                    .distinct()
                    .toList();
            return montar(de, formacao, titulares, banco(titulares), origens);
        }

        /** Relacionados do último jogo que não estão entre os 11 e não estão fora. */
        private List<JogadorProvavel> banco(List<JogadorProvavel> titulares) {
            if (usadas.isEmpty()) {
                return List.of();
            }
            EscalacaoUsada ultima = usadas.getFirst();
            List<String> nomes = titulares.stream()
                    .map(JogadorProvavel::nome)
                    .filter(Objects::nonNull)
                    .toList();
            List<String> relacionados = new ArrayList<>(ultima.nomes());
            relacionados.addAll(ultima.reservas());
            List<Origem> origem = List.of(Origem.partida(ultima.partidaId()), Origem.fato(ultima.fatoId()));
            return relacionados.stream()
                    .filter(n -> NomeDeJogador.achar(n, nomes).isEmpty())
                    .map(n -> provavel(new Uso(n, posicaoDe(n), 0, origem), null, situacaoDe(n), null, null))
                    .filter(j -> j.status() == null || !j.status().fora())
                    .toList();
        }

        private EscalacaoProvavel montar(
                Base de,
                String formacao,
                List<JogadorProvavel> titulares,
                List<JogadorProvavel> reservas,
                List<Origem> origens) {
            return new EscalacaoProvavel(
                    e.partida().id(),
                    e.adversarioId(),
                    e.adversarioNome(),
                    de,
                    formacao,
                    null,
                    titulares,
                    reservas,
                    fora(),
                    comparar(titulares),
                    origens);
        }

        private EscalacaoProvavel semDado() {
            return new EscalacaoProvavel(
                    e.partida().id(),
                    e.adversarioId(),
                    e.adversarioNome(),
                    null,
                    null,
                    SEM_ESCALACAO,
                    List.of(),
                    List.of(),
                    fora(),
                    null,
                    List.of());
        }

        private EscalacaoProvavel.Comparacao comparar(List<JogadorProvavel> titulares) {
            if (usadas.isEmpty()) {
                return null;
            }
            EscalacaoUsada ultima = usadas.getFirst();
            List<String> agora = titulares.stream()
                    .map(JogadorProvavel::nome)
                    .filter(Objects::nonNull)
                    .toList();
            return new EscalacaoProvavel.Comparacao(
                    ultima.partidaId(),
                    ultima.dataHora(),
                    ultima.formacao(),
                    EscalacaoProvavel.ausentes(agora, ultima.nomes()),
                    EscalacaoProvavel.ausentes(ultima.nomes(), agora));
        }

        private List<JogadorFora> fora() {
            List<String> ultimos =
                    usadas.isEmpty() ? List.of() : usadas.getFirst().nomes();
            return situacoes.stream()
                    .filter(s -> s.status().fora())
                    .map(s -> new JogadorFora(
                            s.nome(),
                            s.status(),
                            s.selo(),
                            NomeDeJogador.achar(s.nome(), ultimos).isPresent(),
                            s.origens()))
                    .toList();
        }

        // --- um jogador ------------------------------------------------------------------------------------

        private JogadorProvavel provavel(
                Uso u, DesenhoDaFormacao.Lugar lugar, Situacao s, String motivoDaEntrada, String substitui) {
            List<Citacao> citam = citacoes.stream()
                    .filter(c ->
                            NomeDeJogador.achar(u.nome(), c.leitura().nomes()).isPresent())
                    .toList();
            List<Origem> origens = new ArrayList<>(u.origens());
            citam.forEach(c -> origens.add(Origem.fato(c.fato().id())));
            if (s != null) {
                origens.addAll(s.origens());
            }
            return jogador(
                    u.nome(),
                    u.posicao(),
                    lugar,
                    Selos.maisForte(citam.stream().map(Citacao::selo).toList()),
                    s,
                    motivoDaEntrada != null ? motivoDaEntrada : s == null ? null : s.observacao(),
                    substitui,
                    origens.stream().distinct().toList());
        }

        private JogadorProvavel jogador(
                String nome,
                LinhaDoCampo posicao,
                DesenhoDaFormacao.Lugar lugar,
                SeloDoRelatorio selo,
                Situacao s,
                String observacao,
                String substitui,
                List<Origem> origens) {
            return new JogadorProvavel(
                    nome,
                    posicao != null ? posicao : lugar == null ? null : lugar.linha(),
                    lugar == null ? null : lugar.x(),
                    lugar == null ? null : lugar.y(),
                    selo,
                    s == null ? null : s.status(),
                    s == null ? null : s.selo(),
                    cartoesDe(nome),
                    usoDe(nome).map(Uso::vezes).orElse(0),
                    recentes.size(),
                    observacao,
                    substitui,
                    origens);
        }

        private DesenhoDaFormacao.Lugar lugar(List<DesenhoDaFormacao.Lugar> lugares, int i) {
            return lugares.isEmpty() ? null : lugares.get(i);
        }

        private Optional<Uso> usoDe(String nome) {
            return NomeDeJogador.achar(nome, usos.stream().map(Uso::nome).toList())
                    .flatMap(n -> usos.stream().filter(u -> u.nome().equals(n)).findFirst());
        }

        private LinhaDoCampo posicaoDe(String nome) {
            return usoDe(nome).map(Uso::posicao).orElse(null);
        }

        private Situacao situacaoDe(String nome) {
            return NomeDeJogador.achar(
                            nome, situacoes.stream().map(Situacao::nome).toList())
                    .flatMap(n ->
                            situacoes.stream().filter(s -> s.nome().equals(n)).findFirst())
                    .orElse(null);
        }

        // --- histórico e fontes ----------------------------------------------------------------------------

        /** A mais usada nas escalações recentes; no empate, a usada por último. */
        private String formacaoMaisUsada() {
            Map<String, Integer> vezes = new LinkedHashMap<>();
            recentes.stream()
                    .map(EscalacaoUsada::formacao)
                    .filter(Objects::nonNull)
                    .forEach(f -> vezes.merge(f, 1, Integer::sum));
            int maior =
                    vezes.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            return vezes.entrySet().stream()
                    .filter(v -> v.getValue() == maior)
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse(null);
        }

        /** Quem foi titular nas escalações recentes, de quem mais jogou para quem menos (empate: o último). */
        private List<Uso> usos() {
            Map<String, Uso> porNome = new LinkedHashMap<>();
            for (EscalacaoUsada u : recentes) {
                for (EscalacaoUsada.Titular t : u.titulares()) {
                    String chave =
                            NomeDeJogador.achar(t.nome(), porNome.keySet()).orElse(t.nome());
                    Uso antes = porNome.get(chave);
                    List<Origem> origens = new ArrayList<>(antes == null ? List.of() : antes.origens());
                    origens.add(Origem.partida(u.partidaId()));
                    origens.add(Origem.fato(u.fatoId()));
                    porNome.put(
                            chave,
                            new Uso(
                                    chave,
                                    antes != null && antes.posicao() != null ? antes.posicao() : t.posicao(),
                                    antes == null ? 1 : antes.vezes() + 1,
                                    origens));
                }
            }
            return porNome.values().stream()
                    .sorted(Comparator.comparingInt(Uso::vezes).reversed())
                    .toList();
        }

        /** Prováveis escalações publicadas depois do último jogo do adversário, com algum nome legível. */
        private List<Citacao> citacoes() {
            Instant ultimo = jogos.isEmpty() ? Instant.MIN : jogos.getLast().dataHora();
            return CalculoDoDossie.porReferencia(fatos).stream()
                    .filter(f -> f.tipo() == TipoDeFato.PROVAVEL_ESCALACAO
                            && CalculoDoDossie.conta(f)
                            && f.situacao() != SituacaoDoFato.CONTESTADO
                            && CalculoDoDossie.referencia(f).isAfter(ultimo))
                    .map(f -> new Citacao(
                            f,
                            CalculoDoDossie.referencia(f),
                            SeloDoRelatorio.de(f.confianca(), f.situacao()),
                            LeituraDeEscalacao.ler(f.valor().get("valor"))))
                    .filter(c -> !c.leitura().nomes().isEmpty())
                    .toList();
        }

        // --- cartões e disponibilidade ---------------------------------------------------------------------

        /**
         * Conta os cartões de cada jogador pelas regras da competição. A fonte que trouxe a escalação do
         * jogo é a que cobriu os cartões dele; jogo sem cobertura deixa a conta inteira sem dado.
         *
         * @return por que não há conta; nulo se há
         */
        private String contarCartoes() {
            if (jogos.isEmpty()) {
                return SEM_JOGOS;
            }
            if (usadas.size() < jogos.size()) {
                return "As fontes cobrem os cartões de " + usadas.size() + " dos " + jogos.size()
                        + " jogos do adversário na competição";
            }
            Map<UUID, UUID> fontePorJogo =
                    usadas.stream().collect(Collectors.toMap(EscalacaoUsada::partidaId, EscalacaoUsada::fonteId));
            for (FatoVerificado f : CalculoDoDossie.porReferencia(fatos)) {
                String atleta = f.valor().get("atleta");
                if (f.tipo() == TipoDeFato.CARTAO
                        && CalculoDoDossie.conta(f)
                        && atleta != null
                        && f.origem().fonteId().equals(fontePorJogo.get(f.partidaId()))) {
                    String chave =
                            NomeDeJogador.achar(atleta, fatosDeCartao.keySet()).orElse(atleta);
                    fatosDeCartao.computeIfAbsent(chave, k -> new ArrayList<>()).add(f);
                }
            }
            List<JogoDoClube> ordem = jogos.stream()
                    .map(p -> new JogoDoClube(p.id(), e.numeroDaRodada().getOrDefault(p.id(), 0), true))
                    .toList();
            // Jogos da competição que o adversário ainda faz antes deste: neles a suspensão é cumprida.
            int antesDeste = (int) e.partidasDoAdversario().stream()
                    .filter(p -> p.situacao() == SituacaoPartida.AGENDADA
                            && p.dataHora().isAfter(jogos.getLast().dataHora())
                            && p.dataHora().isBefore(inicio)
                            && !p.id().equals(e.partida().id()))
                    .count();
            fatosDeCartao.forEach((nome, doJogador) -> {
                UUID atleta = UUID.randomUUID();
                List<Cartao> lista = doJogador.stream()
                        .map(f -> new Cartao(
                                f.id(),
                                e.partida().clubeId(),
                                f.partidaId(),
                                e.partida().competicaoId(),
                                atleta,
                                TipoCartao.valueOf(f.valor().get("tipo")),
                                null,
                                f.registradoEm()))
                        .toList();
                SituacaoDisciplinar s = disciplina.calcular(e.regulamento(), ordem, lista);
                cartoes.put(
                        nome,
                        new CartoesDoJogador(
                                s.amarelosAcumulados(),
                                Math.max(0, s.jogosDeSuspensao() - antesDeste),
                                s.estado() == EstadoDisciplinar.PENDURADO));
            });
            return null;
        }

        Metrica<List<JogadorComCartoes>> comCartoes() {
            if (semCartoes != null) {
                return Metrica.semDado(semCartoes);
            }
            return Metrica.de(
                    cartoes.entrySet().stream()
                            .filter(c ->
                                    c.getValue().pendurado() || c.getValue().jogosDeSuspensao() > 0)
                            .map(c -> new JogadorComCartoes(
                                    c.getKey(),
                                    c.getValue(),
                                    seloDosCartoes(c.getKey()),
                                    origensDosCartoes(c.getKey())))
                            .sorted(Comparator.comparing(JogadorComCartoes::nome))
                            .toList(),
                    usadas.stream().map(u -> Origem.fato(u.fatoId())).toList());
        }

        private SeloDoRelatorio seloDosCartoes(String nome) {
            return Selos.maisFraco(fatosDeCartao.get(nome).stream()
                    .map(f -> SeloDoRelatorio.de(f.confianca(), f.situacao()))
                    .toList());
        }

        private Metrica<CartoesDoJogador> cartoesDe(String nome) {
            if (semCartoes != null) {
                return Metrica.semDado(semCartoes);
            }
            Optional<String> comCartao = NomeDeJogador.achar(nome, cartoes.keySet());
            if (comCartao.isEmpty()) {
                // "Nenhum amarelo" só quando não há cartão de alguém que possa ser ele com outro nome.
                Optional<String> duvida = cartoes.keySet().stream()
                        .filter(n -> NomeDeJogador.parecido(nome, n)
                                && NomeDeJogador.achar(n, relacionados()).isEmpty())
                        .findFirst();
                if (duvida.isPresent()) {
                    return Metrica.semDado("Há cartão de " + duvida.get() + ", que pode ser ele com outro nome");
                }
            }
            return comCartao
                    .map(n -> Metrica.de(cartoes.get(n), origensDosCartoes(n)))
                    .orElseGet(() -> Metrica.de(
                            new CartoesDoJogador(0, 0, false),
                            usadas.stream().map(u -> Origem.fato(u.fatoId())).toList()));
        }

        /** Todos os nomes das escalações usadas, titulares e banco. */
        private List<String> relacionados() {
            return usadas.stream()
                    .flatMap(u -> java.util.stream.Stream.concat(u.nomes().stream(), u.reservas().stream()))
                    .distinct()
                    .toList();
        }

        private List<Origem> origensDosCartoes(String nome) {
            return fatosDeCartao.get(nome).stream()
                    .map(f -> Origem.fato(f.id()))
                    .toList();
        }

        /** O que as fontes dizem de cada jogador, com a conta de cartões por baixo. */
        private List<Situacao> situacoes() {
            Map<UUID, FatoVerificado> porId =
                    fatos.stream().collect(Collectors.toMap(FatoVerificado::id, f -> f, (a, b) -> a));
            List<Situacao> lista = new ArrayList<>();
            for (JogadorDoAdversario j : CalculoDoDossie.jogadores(fatos)) {
                if (j.status().temDado()) {
                    Instant quando = j.status().origens().stream()
                            .map(o -> CalculoDoDossie.referencia(porId.get(o.id())))
                            .max(Comparator.naturalOrder())
                            .orElseThrow();
                    noticia(j, quando).ifPresent(lista::add);
                }
            }
            cartoes.forEach((nome, c) -> {
                StatusProvavel status = c.jogosDeSuspensao() > 0
                        ? StatusProvavel.SUSPENSO
                        : c.pendurado() ? StatusProvavel.PENDURADO : null;
                Optional<String> noticiado = NomeDeJogador.achar(
                        nome, lista.stream().map(Situacao::nome).toList());
                // Lesão e suspensão noticiadas dizem mais que os cartões; "disponível" e "incerto", menos.
                boolean vale = noticiado
                        .flatMap(n ->
                                lista.stream().filter(s -> s.nome().equals(n)).findFirst())
                        .map(s -> !s.status().fora())
                        .orElse(true);
                if (status == null || !vale) {
                    return;
                }
                noticiado.ifPresent(n -> lista.removeIf(s -> s.nome().equals(n)));
                lista.add(new Situacao(nome, status, seloDosCartoes(nome), origensDosCartoes(nome), null, null));
            });
            return lista;
        }

        private Optional<Situacao> noticia(JogadorDoAdversario j, Instant quando) {
            StatusDoJogador s = j.status().valor();
            boolean relacionadoDepois = usadas.stream()
                    .filter(u -> u.dataHora().isAfter(quando))
                    .anyMatch(u -> NomeDeJogador.achar(j.nome(), u.nomes()).isPresent()
                            || NomeDeJogador.achar(j.nome(), u.reservas()).isPresent());
            if (relacionadoDepois) {
                return Optional.empty(); // já voltou a ser relacionado: a notícia venceu
            }
            boolean jogouDepois = !jogos.isEmpty() && jogos.getLast().dataHora().isAfter(quando);
            StatusProvavel status = switch (s.situacao()) {
                case LESIONADO -> StatusProvavel.LESIONADO;
                case SUSPENSO -> jogouDepois ? StatusProvavel.INCERTO : StatusProvavel.SUSPENSO;
                case DISPONIVEL -> StatusProvavel.DISPONIVEL;
                case INCERTO -> StatusProvavel.INCERTO;
            };
            String observacao = status != StatusProvavel.INCERTO
                    ? null
                    : s.situacao() == SituacaoDoJogador.SUSPENSO
                            ? "Suspensão noticiada antes do último jogo: pode já ter cumprido"
                            : "Fontes em conflito sobre a situação dele";
            return Optional.of(
                    new Situacao(j.nome(), status, s.selo(), j.status().origens(), quando, observacao));
        }
    }
}
