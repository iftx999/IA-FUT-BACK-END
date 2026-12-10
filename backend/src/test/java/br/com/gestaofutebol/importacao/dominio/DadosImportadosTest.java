package br.com.gestaofutebol.importacao.dominio;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.importacao.dominio.DadosImportados.Cartao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Competicao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Partida;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Placar;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Situacao;
import br.com.gestaofutebol.importacao.dominio.DadosImportados.Time;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DadosImportadosTest {

    private static final Competicao LIGA = new Competicao("71", "Brasileirão", 2026);
    private static final Time A = new Time("1", "A");
    private static final Time B = new Time("2", "B");

    private static Partida partida(String id, Situacao s, Placar p, List<Cartao> cartoes) {
        return new Partida(id, 1, Instant.parse("2026-05-01T22:00:00Z"), s, A, B, p, cartoes);
    }

    @Test
    void dadoCompletoEhAceito() {
        assertThatNoException()
                .isThrownBy(() -> new DadosImportados(
                        LIGA,
                        List.of(
                                partida(
                                        "p1",
                                        Situacao.ENCERRADA,
                                        new Placar(1, 0),
                                        List.of(new Cartao(
                                                "c1",
                                                new DadosImportados.Atleta(null, "Zé"),
                                                "1",
                                                DadosImportados.TipoDeCartao.AMARELO,
                                                10))),
                                partida("p2", Situacao.AGENDADA, null, null))));
    }

    @Test
    void qualquerFaltaRecusaTudo() {
        assertThatThrownBy(() -> new DadosImportados(LIGA, List.of(partida("p1", Situacao.ENCERRADA, null, null))))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("placar ausente");
        assertThatThrownBy(() ->
                        new DadosImportados(LIGA, List.of(partida("p1", Situacao.AGENDADA, new Placar(0, 0), null))))
                .hasMessageContaining("placar em partida que não começou");
        assertThatThrownBy(() -> new DadosImportados(
                        LIGA,
                        List.of(
                                partida("p1", Situacao.AGENDADA, null, null),
                                partida("p1", Situacao.AGENDADA, null, null))))
                .hasMessageContaining("partida repetida");
        assertThatThrownBy(() -> new DadosImportados(
                        LIGA,
                        List.of(partida(
                                "p1",
                                Situacao.ENCERRADA,
                                new Placar(1, 0),
                                List.of(new Cartao(
                                        "c1",
                                        new DadosImportados.Atleta("9", "Zé"),
                                        "99",
                                        DadosImportados.TipoDeCartao.AMARELO,
                                        10))))))
                .hasMessageContaining("time do cartão não joga a partida");
        assertThatThrownBy(() -> new DadosImportados(null, List.of())).hasMessageContaining("competição ausente");
        assertThatThrownBy(() -> new DadosImportados(new Competicao("71", "Liga", 1800), List.of()))
                .hasMessageContaining("temporada");
    }

    @Test
    void classificacaoOficialEOpcionalEValidada() {
        var linha = new DadosImportados.LinhaDaClassificacao(A, 1, 3, 1);
        assertThatNoException()
                .isThrownBy(() -> new DadosImportados(
                        LIGA, List.of(), List.of(linha, new DadosImportados.LinhaDaClassificacao(B, 2, 0, 1))));
        org.assertj.core.api.Assertions.assertThat(new DadosImportados(LIGA, List.of()).classificacao())
                .isEmpty();
        assertThatThrownBy(() -> new DadosImportados(LIGA, List.of(), List.of(linha, linha)))
                .hasMessageContaining("time repetido na classificação");
        assertThatThrownBy(() -> new DadosImportados(
                        LIGA, List.of(), List.of(linha, new DadosImportados.LinhaDaClassificacao(B, 1, 0, 1))))
                .hasMessageContaining("posição repetida");
        assertThatThrownBy(() -> new DadosImportados(
                        LIGA, List.of(), List.of(new DadosImportados.LinhaDaClassificacao(A, 1, -1, 1))))
                .hasMessageContaining("negativos");
    }
}
