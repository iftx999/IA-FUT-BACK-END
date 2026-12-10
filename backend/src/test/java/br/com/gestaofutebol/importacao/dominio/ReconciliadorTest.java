package br.com.gestaofutebol.importacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.importacao.dominio.Reconciliador.Candidato;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReconciliadorTest {

    private final Reconciliador reconciliador = new Reconciliador(0.6);

    private static final Candidato GREMIO = new Candidato(UUID.randomUUID(), "Grêmio");
    private static final Candidato SAO_PAULO = new Candidato(UUID.randomUUID(), "São Paulo");
    private static final Candidato ATLETICO_MG = new Candidato(UUID.randomUUID(), "Atlético Mineiro");
    private static final Candidato ATLETICO_GO = new Candidato(UUID.randomUUID(), "Atlético Goianiense");
    private static final Candidato AMERICA_MG = new Candidato(UUID.randomUUID(), "América-MG");
    private static final List<Candidato> TIMES = List.of(GREMIO, SAO_PAULO, ATLETICO_MG, ATLETICO_GO, AMERICA_MG);

    @ParameterizedTest(name = "\"{0}\" liga sozinho")
    @CsvSource({
        "Grêmio FBPA",
        "GREMIO",
        "Gremio",
        "São Paulo FC",
        "Sao Paulo Futebol Clube",
        "america mg",
        "América (MG)"
    })
    void nomeIdenticoDepoisDeNormalizarLiga(String nomeNaFonte) {
        var r = reconciliador.reconciliar(nomeNaFonte, TipoDeEntidade.TIME, TIMES);
        assertThat(r.ligado()).isPresent();
    }

    @Test
    void abreviacaoNaoLigaMasSugere() {
        var r = reconciliador.reconciliar("Atlético-MG", TipoDeEntidade.TIME, TIMES);
        assertThat(r.ligado()).isEmpty();
        assertThat(r.sugestoes()).contains(ATLETICO_MG.id());
    }

    @Test
    void nomeGenericoComVariosParecidosVaiParaRevisao() {
        var r = reconciliador.reconciliar("Atlético", TipoDeEntidade.TIME, TIMES);
        assertThat(r.ligado()).isEmpty();
        assertThat(r.sugestoes()).contains(ATLETICO_MG.id(), ATLETICO_GO.id()).doesNotContain(GREMIO.id());
    }

    @Test
    void homonimosNuncaSaoLigadosSozinhos() {
        var um = new Candidato(UUID.randomUUID(), "Gabriel Souza");
        var outro = new Candidato(UUID.randomUUID(), "Gabriel  Souza");
        var r = reconciliador.reconciliar("Gabriel Souza", TipoDeEntidade.ATLETA, List.of(um, outro));
        assertThat(r.ligado()).isEmpty();
        assertThat(r.sugestoes()).containsExactlyInAnyOrder(um.id(), outro.id());
    }

    @Test
    void atletaComAcentoDiferenteLigaEAbreviadoSoSugere() {
        var joao = new Candidato(UUID.randomUUID(), "João Pedro");
        var gomez = new Candidato(UUID.randomUUID(), "Gustavo Gómez");
        var elenco = List.of(joao, gomez, new Candidato(UUID.randomUUID(), "Raphael Veiga"));
        assertThat(reconciliador
                        .reconciliar("JOAO PEDRO", TipoDeEntidade.ATLETA, elenco)
                        .ligado())
                .contains(joao.id());
        var abreviado = reconciliador.reconciliar("G. Gómez", TipoDeEntidade.ATLETA, elenco);
        assertThat(abreviado.ligado()).isEmpty();
        assertThat(abreviado.sugestoes()).first().isEqualTo(gomez.id());
    }

    @Test
    void semNadaParecidoNaoHaSugestao() {
        var r = reconciliador.reconciliar("Flamengo", TipoDeEntidade.TIME, TIMES);
        assertThat(r.ligado()).isEmpty();
        assertThat(r.sugestoes()).isEmpty();
        assertThat(reconciliador.reconciliar("  ", TipoDeEntidade.TIME, TIMES).ligado())
                .isEmpty();
    }

    @Test
    void siglasDeAtletaNaoSaoRemovidas() {
        // "Se" é palavra de clube, mas em atleta faz parte do nome.
        assertThat(NomeNaFonte.normalizar("Zé da Silva", TipoDeEntidade.ATLETA)).isEqualTo("ze da silva");
        assertThat(NomeNaFonte.normalizar("Sport Club do Recife", TipoDeEntidade.TIME))
                .isEqualTo("sport recife");
    }
}
