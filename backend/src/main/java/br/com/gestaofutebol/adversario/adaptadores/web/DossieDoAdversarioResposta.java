package br.com.gestaofutebol.adversario.adaptadores.web;

import br.com.gestaofutebol.adversario.dominio.BolaParada;
import br.com.gestaofutebol.adversario.dominio.Desempenho;
import br.com.gestaofutebol.adversario.dominio.DossieGerado;
import br.com.gestaofutebol.adversario.dominio.FormacaoCitada;
import br.com.gestaofutebol.adversario.dominio.Formacoes;
import br.com.gestaofutebol.adversario.dominio.JogadorDoAdversario;
import br.com.gestaofutebol.adversario.dominio.JogoRecente;
import br.com.gestaofutebol.adversario.dominio.Metrica;
import br.com.gestaofutebol.adversario.dominio.Origem;
import br.com.gestaofutebol.adversario.dominio.Resultado;
import br.com.gestaofutebol.adversario.dominio.SituacaoDoJogador;
import br.com.gestaofutebol.adversario.dominio.StatusDoJogador;
import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Dossiê do adversário. Toda métrica traz {@code origens} (partidas e fatos usados) e, quando falta
 * dado, {@code semDado} com o motivo e o valor nulo.
 */
record DossieDoAdversarioResposta(
        UUID id,
        int versao,
        Instant geradoEm,

        @Schema(description = "Versão da estrutura do dossiê")
        int formato,

        UUID partidaId,
        UUID competicaoId,
        UUID adversarioId,
        String adversarioNome,

        @Schema(description = "Data da partida: só entram jogos encerrados antes dela")
        Instant referenciaEm,

        @Schema(description = "Últimos jogos, do mais recente")
        FormaResposta forma,

        DesempenhoResposta geral,
        DesempenhoResposta comoMandante,
        DesempenhoResposta comoVisitante,
        FormacoesResposta formacoes,
        NomesResposta maisUtilizados,
        List<JogadorResposta> jogadores,

        @Schema(description = "Pênaltis, faltas e escanteios do adversário, cada um com dado ou sem dado (T027)")
        BolaParadaResposta bolaParada) {

    static DossieDoAdversarioResposta de(DossieGerado g) {
        var d = g.dossie();
        return new DossieDoAdversarioResposta(
                g.id(),
                g.versao(),
                g.geradoEm(),
                d.formato(),
                d.partidaId(),
                d.competicaoId(),
                d.adversarioId(),
                d.adversarioNome(),
                d.referenciaEm(),
                FormaResposta.de(d.forma()),
                DesempenhoResposta.de(d.geral()),
                DesempenhoResposta.de(d.comoMandante()),
                DesempenhoResposta.de(d.comoVisitante()),
                FormacoesResposta.de(d.formacoes()),
                NomesResposta.de(d.maisUtilizados()),
                d.jogadores().stream().map(JogadorResposta::de).toList(),
                BolaParadaResposta.de(d.bolaParada()));
    }

    record CobradorDePenaltiResposta(String nome, int cobrancas, int convertidas, List<UUID> fatos) {

        static CobradorDePenaltiResposta de(BolaParada.CobradorDePenalti c) {
            return new CobradorDePenaltiResposta(c.nome(), c.cobrancas(), c.convertidas(), c.fatos());
        }
    }

    record PenaltisDoTimeResposta(
            int cobrancas,
            int convertidas,

            @Schema(description = "Do principal (mais cobranças; no empate, quem cobrou por último) aos alternativos")
            List<CobradorDePenaltiResposta> cobradores) {

        static PenaltisDoTimeResposta de(BolaParada.Penaltis p) {
            return new PenaltisDoTimeResposta(
                    p.cobrancas(),
                    p.convertidas(),
                    p.cobradores().stream().map(CobradorDePenaltiResposta::de).toList());
        }
    }

    record PenaltisResposta(
            @Schema(nullable = true) PenaltisDoTimeResposta valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static PenaltisResposta de(Metrica<BolaParada.Penaltis> m) {
            return new PenaltisResposta(converter(m, PenaltisDoTimeResposta::de), m.semDado(), OrigemResposta.de(m));
        }
    }

    record CobradorDeFaltaResposta(String nome, int cobrancas, int gols) {}

    record FaltasResposta(
            @Schema(types = {"array", "null"}) List<CobradorDeFaltaResposta> valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static FaltasResposta de(Metrica<BolaParada.Faltas> m) {
            return new FaltasResposta(
                    converter(
                            m,
                            f -> f.cobradores().stream()
                                    .map(c -> new CobradorDeFaltaResposta(c.nome(), c.cobrancas(), c.gols()))
                                    .toList()),
                    m.semDado(),
                    OrigemResposta.de(m));
        }
    }

    record CobradorDeEscanteioResposta(String nome, String lado, int cobrancas) {}

    record FinalizadorDeEscanteioResposta(String nome, int finalizacoes) {}

    record EscanteiosDoTimeResposta(
            List<CobradorDeEscanteioResposta> cobradores, List<FinalizadorDeEscanteioResposta> finalizadores) {}

    record EscanteiosResposta(
            @Schema(nullable = true) EscanteiosDoTimeResposta valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static EscanteiosResposta de(Metrica<BolaParada.Escanteios> m) {
            return new EscanteiosResposta(
                    converter(
                            m,
                            e -> new EscanteiosDoTimeResposta(
                                    e.cobradores().stream()
                                            .map(c ->
                                                    new CobradorDeEscanteioResposta(c.nome(), c.lado(), c.cobrancas()))
                                            .toList(),
                                    e.finalizadores().stream()
                                            .map(f -> new FinalizadorDeEscanteioResposta(f.nome(), f.finalizacoes()))
                                            .toList())),
                    m.semDado(),
                    OrigemResposta.de(m));
        }
    }

    record BolaParadaResposta(PenaltisResposta penaltis, FaltasResposta faltas, EscanteiosResposta escanteios) {

        static BolaParadaResposta de(BolaParada b) {
            return new BolaParadaResposta(
                    PenaltisResposta.de(b.penaltis()),
                    FaltasResposta.de(b.faltas()),
                    EscanteiosResposta.de(b.escanteios()));
        }
    }

    record OrigemResposta(Origem.Tipo tipo, UUID id) {

        static List<OrigemResposta> de(Metrica<?> m) {
            return m.origens().stream()
                    .map(o -> new OrigemResposta(o.tipo(), o.id()))
                    .toList();
        }
    }

    private static <T, R> R converter(Metrica<T> m, Function<T, R> conversor) {
        return m.temDado() ? conversor.apply(m.valor()) : null;
    }

    record JogoResposta(
            UUID partidaId,
            Instant dataHora,
            boolean mandante,
            UUID oponenteId,
            @Schema(types = {"string", "null"}) String oponenteNome,
            int golsPro,
            int golsContra,
            Resultado resultado) {

        static JogoResposta de(JogoRecente j) {
            return new JogoResposta(
                    j.partidaId(),
                    j.dataHora(),
                    j.mandante(),
                    j.oponenteId(),
                    j.oponenteNome(),
                    j.golsPro(),
                    j.golsContra(),
                    j.resultado());
        }
    }

    record FormaResposta(
            @Schema(types = {"array", "null"}) List<JogoResposta> valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static FormaResposta de(Metrica<List<JogoRecente>> m) {
            return new FormaResposta(
                    converter(m, l -> l.stream().map(JogoResposta::de).toList()), m.semDado(), OrigemResposta.de(m));
        }
    }

    record NumerosResposta(
            int jogos,
            int vitorias,
            int empates,
            int derrotas,
            int golsPro,
            int golsContra,
            BigDecimal mediaGolsPro,
            BigDecimal mediaGolsContra) {

        static NumerosResposta de(Desempenho d) {
            return new NumerosResposta(
                    d.jogos(),
                    d.vitorias(),
                    d.empates(),
                    d.derrotas(),
                    d.golsPro(),
                    d.golsContra(),
                    d.mediaGolsPro(),
                    d.mediaGolsContra());
        }
    }

    record DesempenhoResposta(
            @Schema(nullable = true) NumerosResposta valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static DesempenhoResposta de(Metrica<Desempenho> m) {
            return new DesempenhoResposta(converter(m, NumerosResposta::de), m.semDado(), OrigemResposta.de(m));
        }
    }

    record FormacaoCitadaResposta(String formacao, int citacoes) {

        static FormacaoCitadaResposta de(FormacaoCitada c) {
            return new FormacaoCitadaResposta(c.formacao(), c.citacoes());
        }
    }

    record FormacoesDoTimeResposta(
            @Schema(description = "A mais citada; no empate, a citada mais recentemente")
            FormacaoCitadaResposta maisUsada,

            List<FormacaoCitadaResposta> variacoes) {

        static FormacoesDoTimeResposta de(Formacoes f) {
            return new FormacoesDoTimeResposta(
                    FormacaoCitadaResposta.de(f.maisUsada()),
                    f.variacoes().stream().map(FormacaoCitadaResposta::de).toList());
        }
    }

    record FormacoesResposta(
            @Schema(nullable = true) FormacoesDoTimeResposta valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static FormacoesResposta de(Metrica<Formacoes> m) {
            return new FormacoesResposta(converter(m, FormacoesDoTimeResposta::de), m.semDado(), OrigemResposta.de(m));
        }
    }

    record NomesResposta(
            @Schema(types = {"array", "null"}) List<String> valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static NomesResposta de(Metrica<List<String>> m) {
            return new NomesResposta(m.valor(), m.semDado(), OrigemResposta.de(m));
        }
    }

    record NumeroResposta(
            @Schema(types = {"integer", "null"}) Integer valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static NumeroResposta de(Metrica<Integer> m) {
            return new NumeroResposta(m.valor(), m.semDado(), OrigemResposta.de(m));
        }
    }

    record TextoResposta(
            @Schema(types = {"string", "null"}) String valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static TextoResposta de(Metrica<String> m) {
            return new TextoResposta(m.valor(), m.semDado(), OrigemResposta.de(m));
        }
    }

    record SituacaoResposta(SituacaoDoJogador situacao, SeloDoRelatorio selo, String rotuloDoSelo) {

        static SituacaoResposta de(StatusDoJogador s) {
            return new SituacaoResposta(s.situacao(), s.selo(), s.selo().rotulo());
        }
    }

    record StatusResposta(
            @Schema(nullable = true) SituacaoResposta valor,
            @Schema(types = {"string", "null"}) String semDado,
            List<OrigemResposta> origens) {

        static StatusResposta de(Metrica<StatusDoJogador> m) {
            return new StatusResposta(converter(m, SituacaoResposta::de), m.semDado(), OrigemResposta.de(m));
        }
    }

    record JogadorResposta(
            String nome,
            StatusResposta status,
            NumeroResposta minutos,
            NumeroResposta participacoesEmGol,
            NumeroResposta cartoes,
            TextoResposta formaRecente) {

        static JogadorResposta de(JogadorDoAdversario j) {
            return new JogadorResposta(
                    j.nome(),
                    StatusResposta.de(j.status()),
                    NumeroResposta.de(j.minutos()),
                    NumeroResposta.de(j.participacoesEmGol()),
                    NumeroResposta.de(j.cartoes()),
                    TextoResposta.de(j.formaRecente()));
        }
    }
}
