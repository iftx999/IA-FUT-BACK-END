package br.com.gestaofutebol.importacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.elenco.dominio.Atleta;
import br.com.gestaofutebol.elenco.dominio.Posicao;
import br.com.gestaofutebol.importacao.dominio.CatalogoDaFonte.AtletaNaFonte;
import br.com.gestaofutebol.importacao.dominio.SugestaoDeElenco.Linha;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SugestaoDeElencoTest {

    private static final UUID CLUBE = UUID.randomUUID();
    private static final LocalDate NASCIMENTO = LocalDate.of(1993, 9, 1);

    @Test
    void soGoleiroTemPosicaoSugerida() {
        assertThat(PosicaoGeral.GOLEIRO.posicaoDefinida()).contains(Posicao.GOLEIRO);
        assertThat(PosicaoGeral.DEFENSOR.posicaoDefinida()).isEmpty();
        assertThat(PosicaoGeral.MEIO_CAMPISTA.posicaoDefinida()).isEmpty();
        assertThat(PosicaoGeral.ATACANTE.posicaoDefinida()).isEmpty();

        List<Linha> linhas = SugestaoDeElenco.montar(
                List.of(
                        new AtletaNaFonte("1", "Zagueiro", 4, PosicaoGeral.DEFENSOR),
                        new AtletaNaFonte("2", "Goleiro", 1, PosicaoGeral.GOLEIRO),
                        new AtletaNaFonte("3", "Sem posição", null, null)),
                Map.of(),
                Map.of(),
                List.of());
        assertThat(linhas).extracting(l -> l.naFonte().id()).containsExactly("2", "1", "3");
        assertThat(linhas.get(0).posicaoSugerida()).contains(Posicao.GOLEIRO);
        assertThat(linhas.get(1).posicaoSugerida()).isEmpty();
        assertThat(linhas.get(2).posicaoSugerida()).isEmpty();
    }

    @Test
    void ordenaPorSetorENumero() {
        List<Linha> linhas = SugestaoDeElenco.montar(
                List.of(
                        new AtletaNaFonte("9", "Atacante", 9, PosicaoGeral.ATACANTE),
                        new AtletaNaFonte("8", "Meia sem número", null, PosicaoGeral.MEIO_CAMPISTA),
                        new AtletaNaFonte("5", "Volante", 5, PosicaoGeral.MEIO_CAMPISTA),
                        new AtletaNaFonte("3", "Zagueiro", 3, PosicaoGeral.DEFENSOR)),
                Map.of(),
                Map.of(),
                List.of());
        assertThat(linhas).extracting(l -> l.naFonte().id()).containsExactly("3", "5", "8", "9");
    }

    @Test
    void dataDaFonteQuandoHaENulaQuandoNao() {
        List<Linha> linhas = SugestaoDeElenco.montar(
                List.of(
                        new AtletaNaFonte("10413", "Tinga", 2, PosicaoGeral.DEFENSOR),
                        new AtletaNaFonte("1", "Novato", 30, PosicaoGeral.DEFENSOR)),
                Map.of("10413", NASCIMENTO),
                Map.of(),
                List.of());
        assertThat(linhas.get(0).dataNascimento()).isEqualTo(NASCIMENTO);
        assertThat(linhas.get(1).dataNascimento()).isNull();
    }

    @Test
    void ligadoPeloIdDaFonteEstaNoElencoMesmoComOutroNome() {
        Atleta tinga = atleta("Tinga Lima", true);
        List<Linha> linhas = SugestaoDeElenco.montar(
                List.of(new AtletaNaFonte("10413", "Tinga", 2, PosicaoGeral.DEFENSOR)),
                Map.of(),
                Map.of("10413", tinga.id()),
                List.of(tinga));
        assertThat(linhas.getFirst().noElenco()).contains(tinga);
        assertThat(linhas.getFirst().homonimo()).isEmpty();
    }

    @Test
    void homonimoSoQuandoUnicoAtivoESemLigacao() {
        Atleta joao = atleta("Joao Ricardo", true);
        Atleta inativo = atleta("Magrão", false);
        Atleta jaLigado = atleta("Lucas Sasha", true);
        Atleta pedro1 = atleta("Pedro", true);
        Atleta pedro2 = atleta("pedro", true);
        List<Linha> linhas = SugestaoDeElenco.montar(
                List.of(
                        new AtletaNaFonte("10186", "João  Ricardo", 1, PosicaoGeral.GOLEIRO),
                        new AtletaNaFonte("286927", "Magrão", 30, PosicaoGeral.GOLEIRO),
                        new AtletaNaFonte("777", "Lucas Sasha", 5, PosicaoGeral.MEIO_CAMPISTA),
                        new AtletaNaFonte("888", "Pedro", 7, PosicaoGeral.ATACANTE)),
                Map.of(),
                Map.of("1069", jaLigado.id()),
                List.of(joao, inativo, jaLigado, pedro1, pedro2));

        assertThat(linha(linhas, "10186").homonimo()).contains(joao);
        assertThat(linha(linhas, "286927").homonimo()).isEmpty();
        assertThat(linha(linhas, "777").homonimo()).isEmpty();
        assertThat(linha(linhas, "888").homonimo()).isEmpty();
        assertThat(linhas).allSatisfy(l -> assertThat(l.noElenco()).isEmpty());
    }

    private static Linha linha(List<Linha> linhas, String id) {
        return linhas.stream()
                .filter(l -> l.naFonte().id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static Atleta atleta(String nome, boolean ativo) {
        return new Atleta(UUID.randomUUID(), CLUBE, nome, Posicao.ZAGUEIRO, NASCIMENTO, ativo);
    }
}
