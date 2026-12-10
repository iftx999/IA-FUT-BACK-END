package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartidaTest {

    private static final Instant DATA = Instant.parse("2027-04-18T19:00:00Z");
    private static final Instant AGORA = Instant.parse("2027-04-18T21:00:00Z");
    private static final UUID MANDANTE = UUID.randomUUID();
    private static final UUID VISITANTE = UUID.randomUUID();

    private final Competicao competicao =
            Competicao.nova(UUID.randomUUID(), "Brasileirão", null, 2027, TipoCompeticao.PONTOS_CORRIDOS);
    private final Rodada rodada = Rodada.nova(competicao, 1, null);

    private Partida agendada() {
        return Partida.agendada(rodada, DATA, MANDANTE, VISITANTE);
    }

    @Test
    void nasceAgendadaSemPlacar() {
        Partida p = agendada();
        assertThat(p.situacao()).isEqualTo(SituacaoPartida.AGENDADA);
        assertThat(p.placarOpcional()).isEmpty();
        assertThat(p.encerramentoPublicado()).isFalse();
        assertThat(p.envolve(MANDANTE)).isTrue();
    }

    @Test
    void mandanteNaoPodeSerIgualAoVisitante() {
        assertThatThrownBy(() -> Partida.agendada(rodada, DATA, MANDANTE, MANDANTE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("diferentes");
        assertThatThrownBy(() -> agendada().comDados(rodada, DATA, VISITANTE, VISITANTE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void encerradaExigePlacarEAgendadaNaoTemPlacar() {
        assertThatThrownBy(() -> agendada().comResultado(SituacaoPartida.ENCERRADA, null, AGORA))
                .hasMessageContaining("placar");
        assertThatThrownBy(() -> agendada().comResultado(SituacaoPartida.AGENDADA, new Placar(1, 0), AGORA))
                .hasMessageContaining("placar");
        assertThatThrownBy(() -> new Placar(-1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void primeiroEncerramentoGeraEventoComOPlacar() {
        Partida.ResultadoRegistrado r = agendada().comResultado(SituacaoPartida.ENCERRADA, new Placar(2, 1), AGORA);

        assertThat(r.partida().situacao()).isEqualTo(SituacaoPartida.ENCERRADA);
        assertThat(r.partida().encerramentoPublicado()).isTrue();
        assertThat(r.evento()).hasValueSatisfying(e -> {
            assertThat(e.partidaId()).isEqualTo(r.partida().id());
            assertThat(e.placar()).isEqualTo(new Placar(2, 1));
            assertThat(e.encerradaEm()).isEqualTo(AGORA);
        });
    }

    @Test
    void eventoSaiUmaUnicaVezMesmoCorrigindoOuReabrindo() {
        Partida encerrada = agendada()
                .comResultado(SituacaoPartida.EM_ANDAMENTO, new Placar(0, 0), AGORA)
                .partida()
                .comResultado(SituacaoPartida.ENCERRADA, new Placar(1, 0), AGORA)
                .partida();

        var correcao = encerrada.comResultado(SituacaoPartida.ENCERRADA, new Placar(2, 0), AGORA);
        var reaberta = correcao.partida().comResultado(SituacaoPartida.EM_ANDAMENTO, new Placar(2, 0), AGORA);
        var encerradaDeNovo = reaberta.partida().comResultado(SituacaoPartida.ENCERRADA, new Placar(2, 1), AGORA);

        assertThat(correcao.evento()).isEmpty();
        assertThat(reaberta.evento()).isEmpty();
        assertThat(encerradaDeNovo.evento()).isEmpty();
        assertThat(encerradaDeNovo.partida().placar()).isEqualTo(new Placar(2, 1));
    }

    @Test
    void naoEncerrarNaoGeraEvento() {
        assertThat(agendada().comResultado(SituacaoPartida.ADIADA, null, AGORA).evento())
                .isEmpty();
        assertThat(agendada()
                        .comResultado(SituacaoPartida.EM_ANDAMENTO, new Placar(1, 1), AGORA)
                        .evento())
                .isEmpty();
    }

    @Test
    void rodadaDeOutraCompeticaoNaoServe() {
        Competicao outra = Competicao.nova(competicao.clubeId(), "Copa", null, 2027, TipoCompeticao.MATA_MATA);
        assertThatThrownBy(() -> agendada().comDados(Rodada.nova(outra, 1, "Final"), DATA, MANDANTE, VISITANTE))
                .hasMessageContaining("mesma competição");
    }

    @Test
    void resultadoManualFicaMarcadoEOImportadoTiraAMarca() {
        var manual = agendada().comResultado(SituacaoPartida.ENCERRADA, new Placar(2, 1), AGORA);
        assertThat(manual.partida().resultadoManual()).isTrue();
        var confirmado = manual.partida().comResultado(SituacaoPartida.ENCERRADA, new Placar(2, 1), AGORA, false);
        assertThat(confirmado.partida().resultadoManual()).isFalse();
        // Confirmar pela fonte não publica outro encerramento.
        assertThat(confirmado.evento()).isEmpty();
        assertThat(agendada().resultadoManual()).isFalse();
    }
}
