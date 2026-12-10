package br.com.gestaofutebol.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.calendario.dominio.ConferenciaDaTabela.Diferenca;
import br.com.gestaofutebol.calendario.dominio.ConferenciaDaTabela.Linha;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConferenciaDaTabelaTest {

    private static final UUID GREMIO = UUID.randomUUID();
    private static final UUID BAHIA = UUID.randomUUID();
    private static final UUID SANTOS = UUID.randomUUID();
    private static final UUID CEARA = UUID.randomUUID();
    private static final Map<UUID, String> NOMES =
            Map.of(GREMIO, "Grêmio", BAHIA, "Bahia", SANTOS, "Santos", CEARA, "Ceará");

    private static List<Diferenca> comparar(List<Linha> calculada, List<Linha> oficial) {
        return ConferenciaDaTabela.comparar(calculada, oficial, NOMES::get);
    }

    @Test
    void tabelasIguaisNaoTemDiferenca() {
        var tabela = List.of(new Linha(GREMIO, 1, 10, 4), new Linha(BAHIA, 2, 7, 4));
        assertThat(comparar(tabela, tabela)).isEmpty();
    }

    @Test
    void jogoQueFaltaMudaPontosEPosicoesNaOrdemDaOficial() {
        var calculada = List.of(new Linha(BAHIA, 1, 9, 4), new Linha(GREMIO, 2, 7, 3), new Linha(SANTOS, 3, 4, 4));
        var oficial = List.of(new Linha(GREMIO, 1, 10, 4), new Linha(BAHIA, 2, 9, 4), new Linha(SANTOS, 3, 4, 4));

        var diferencas = comparar(calculada, oficial);

        assertThat(diferencas).extracting(Diferenca::time).containsExactly("Grêmio", "Bahia");
        assertThat(diferencas.getFirst()).isEqualTo(new Diferenca(GREMIO, "Grêmio", 2, 7, 3, 1, 10, 4));
        assertThat(diferencas.getFirst().descrever())
                .isEqualTo("Grêmio: 2º com 7 pts (3 j) na calculada, 1º com 10 pts (4 j) na oficial");
    }

    @Test
    void timeQueSoApareceNumaDasTabelasDiverge() {
        var calculada = List.of(new Linha(GREMIO, 1, 3, 1), new Linha(CEARA, 2, 0, 1));
        var oficial = List.of(new Linha(GREMIO, 1, 3, 1), new Linha(SANTOS, 2, 0, 1));

        var diferencas = comparar(calculada, oficial);

        assertThat(diferencas).extracting(Diferenca::time).containsExactly("Santos", "Ceará");
        assertThat(diferencas.get(0).descrever()).startsWith("Santos: fora da tabela na calculada");
        assertThat(diferencas.get(1).descrever()).endsWith("fora da tabela na oficial");
    }

    @Test
    void mesmaDivergenciaTemAMesmaChave() {
        var a = List.of(
                new Diferenca(GREMIO, "Grêmio", 2, 7, 3, 1, 10, 4), new Diferenca(BAHIA, "Bahia", 1, 9, 4, 2, 9, 4));
        var mesmaEmOutraOrdem = List.of(a.get(1), a.get(0));
        var outra = List.of(new Diferenca(GREMIO, "Grêmio", 2, 8, 4, 1, 10, 4));
        assertThat(ConferenciaDaTabela.chave(a))
                .isEqualTo(ConferenciaDaTabela.chave(mesmaEmOutraOrdem))
                .hasSize(64);
        assertThat(ConferenciaDaTabela.chave(a)).isNotEqualTo(ConferenciaDaTabela.chave(outra));
    }

    @Test
    void timeRepetidoNaTabelaERecusado() {
        var repetida = List.of(new Linha(GREMIO, 1, 3, 1), new Linha(GREMIO, 2, 3, 1));
        assertThatThrownBy(() -> comparar(repetida, List.of())).hasMessageContaining("time repetido");
    }
}
