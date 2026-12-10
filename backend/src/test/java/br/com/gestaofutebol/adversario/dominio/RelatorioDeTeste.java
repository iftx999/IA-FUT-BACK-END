package br.com.gestaofutebol.adversario.dominio;

import br.com.gestaofutebol.verificacao.dominio.SeloDoRelatorio;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Confronto de teste com todos os itens possíveis: forma, desempenho, formação citada, jogadores do
 * adversário em cada situação e o próprio elenco com desfalques.
 */
final class RelatorioDeTeste {

    static final UUID PARTIDA = UUID.randomUUID();
    static final UUID ADV = UUID.randomUUID();
    static final UUID J1 = UUID.randomUUID();
    static final UUID J2 = UUID.randomUUID();
    static final UUID FATO_RESULTADO_J1 = UUID.randomUUID();
    static final UUID FATO_FORMACAO = UUID.randomUUID();
    static final UUID FATO_LESAO = UUID.randomUUID();
    static final UUID FATO_SUSPENSAO = UUID.randomUUID();
    static final UUID FATO_CONFLITO_A = UUID.randomUUID();
    static final UUID FATO_CONFLITO_B = UUID.randomUUID();
    static final UUID ATLETA_LESIONADO = UUID.randomUUID();
    static final UUID ATLETA_PENDURADO = UUID.randomUUID();

    private RelatorioDeTeste() {}

    static MontagemDoRelatorio montagem() {
        return new MontagemDoRelatorio(ZoneId.of("America/Sao_Paulo"));
    }

    static DossieGerado dossieCompleto() {
        JogoRecente jogo1 = new JogoRecente(
                J1,
                Instant.parse("2026-05-20T22:00:00Z"),
                true,
                UUID.randomUUID(),
                "Vila Nova",
                2,
                0,
                Resultado.VITORIA);
        JogoRecente jogo2 = new JogoRecente(
                J2, Instant.parse("2026-05-13T22:00:00Z"), false, UUID.randomUUID(), "União", 1, 3, Resultado.DERROTA);
        List<Origem> partidas = List.of(Origem.partida(J1), Origem.fato(FATO_RESULTADO_J1), Origem.partida(J2));
        var geral = Metrica.de(Desempenho.de(List.of(jogo1, jogo2)), partidas);
        var dossie = new DossieDoAdversario(
                DossieDoAdversario.FORMATO_ATUAL,
                PARTIDA,
                UUID.randomUUID(),
                ADV,
                "Atlético Serrano",
                Instant.parse("2026-06-01T22:00:00Z"),
                Metrica.de(List.of(jogo1, jogo2), partidas),
                geral,
                Metrica.de(Desempenho.de(List.of(jogo1)), List.of(Origem.partida(J1))),
                Metrica.de(Desempenho.de(List.of(jogo2)), List.of(Origem.partida(J2))),
                Metrica.de(
                        new Formacoes(new FormacaoCitada("4-3-3", 1, List.of(FATO_FORMACAO)), List.of()),
                        List.of(Origem.fato(FATO_FORMACAO))),
                Metrica.semDado(CalculoDoDossie.SEM_ESCALACOES),
                List.of(
                        jogador(
                                "Caio Lacerda",
                                SituacaoDoJogador.SUSPENSO,
                                SeloDoRelatorio.CONFIRMADO_OFICIAL,
                                FATO_SUSPENSAO),
                        jogador("Diego Valença", SituacaoDoJogador.LESIONADO, SeloDoRelatorio.IMPRENSA, FATO_LESAO),
                        new JogadorDoAdversario(
                                "Tiago Rocha",
                                Metrica.de(
                                        new StatusDoJogador(SituacaoDoJogador.INCERTO, SeloDoRelatorio.NAO_CONFIRMADO),
                                        List.of(Origem.fato(FATO_CONFLITO_A), Origem.fato(FATO_CONFLITO_B))),
                                Metrica.semDado(CalculoDoDossie.SEM_MINUTOS),
                                Metrica.semDado(CalculoDoDossie.SEM_GOLS),
                                Metrica.semDado(CalculoDoDossie.SEM_CARTOES),
                                Metrica.semDado(CalculoDoDossie.SEM_FORMA))),
                new BolaParada(
                        Metrica.semDado(BolaParada.SEM_PENALTIS),
                        Metrica.semDado(BolaParada.SEM_FALTAS),
                        Metrica.semDado(BolaParada.SEM_ESCANTEIOS)));
        return new DossieGerado(UUID.randomUUID(), 3, Instant.parse("2026-05-31T12:00:00Z"), null, dossie);
    }

    static MontagemDoRelatorio.Entrada entradaCompleta() {
        return new MontagemDoRelatorio.Entrada(
                dossieCompleto(),
                Map.of(
                        FATO_FORMACAO,
                        SeloDoRelatorio.NAO_CONFIRMADO,
                        FATO_RESULTADO_J1,
                        SeloDoRelatorio.CONFIRMADO_OFICIAL),
                // J1 tem resultado oficial; J2 foi lançada à mão (sem fato): o desempenho geral é não confirmado.
                Map.of(J1, SeloDoRelatorio.CONFIRMADO_OFICIAL),
                List.of(new MontagemDoRelatorio.FatoDeEscalacao(FATO_FORMACAO, "Técnico deve repetir o 4-3-3.")),
                List.of(
                        new AtletaDoClube(ATLETA_PENDURADO, "Renan Sá", SituacaoNoElenco.PENDURADO),
                        new AtletaDoClube(ATLETA_LESIONADO, "Marcos Lima", SituacaoNoElenco.LESIONADO)),
                Metrica.semDado(CalculoDoDossie.SEM_CARTOES),
                cruzamento());
    }

    static Cruzamento cruzamento() {
        return new Cruzamento(
                List.of(
                        new Cruzamento.Item(
                                TipoDeItem.RISCO,
                                "Seu time: Marcos Lima (zagueiro) está lesionado.",
                                SeloDoRelatorio.CONFIRMADO_OFICIAL,
                                List.of(Origem.atleta(ATLETA_LESIONADO))),
                        new Cruzamento.Item(
                                TipoDeItem.VANTAGEM,
                                "Adversário sem Caio Lacerda, titular no último jogo: está suspenso.",
                                SeloDoRelatorio.CONFIRMADO_OFICIAL,
                                List.of(Origem.fato(FATO_SUSPENSAO)))),
                List.of(CalculoDoCruzamento.SEM_ESCALACAO_DO_CLUBE));
    }

    static PlanoDoRelatorio planoCompleto() {
        return montagem().montar(entradaCompleta());
    }

    private static JogadorDoAdversario jogador(
            String nome, SituacaoDoJogador situacao, SeloDoRelatorio selo, UUID fato) {
        return new JogadorDoAdversario(
                nome,
                Metrica.de(new StatusDoJogador(situacao, selo), List.of(Origem.fato(fato))),
                Metrica.semDado(CalculoDoDossie.SEM_MINUTOS),
                Metrica.semDado(CalculoDoDossie.SEM_GOLS),
                Metrica.semDado(CalculoDoDossie.SEM_CARTOES),
                Metrica.semDado(CalculoDoDossie.SEM_FORMA));
    }

    static BigDecimal dec(String v) {
        return new BigDecimal(v);
    }
}
