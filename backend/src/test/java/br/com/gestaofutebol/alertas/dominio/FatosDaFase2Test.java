package br.com.gestaofutebol.alertas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Textos e chaves de deduplicação dos alertas da T018. */
class FatosDaFase2Test {

    private static final UUID CLUBE = UUID.randomUUID();

    @Test
    void fadigaTrazOMotivoEUmaChavePorMudanca() {
        UUID atleta = UUID.randomUUID();
        UUID mudanca = UUID.randomUUID();
        var fato = new Fato.FadigaElevada(
                CLUBE,
                atleta,
                "Caio",
                true,
                List.of("285 min jogados em 7 dias (limite: 270)", "3 jogos em 7 dias"),
                mudanca);
        assertThat(fato.titulo()).isEqualTo("Caio está com fadiga alta");
        assertThat(fato.mensagem()).isEqualTo("285 min jogados em 7 dias (limite: 270); 3 jogos em 7 dias.");
        assertThat(fato.chave()).isEqualTo("FADIGA:" + atleta + ":" + mudanca);
        assertThat(new Fato.FadigaElevada(CLUBE, atleta, "Caio", false, List.of("x"), mudanca).titulo())
                .isEqualTo("Caio está com fadiga média");
    }

    @Test
    void falhaDeColetaUmaChavePorSequencia() {
        UUID fonte = UUID.randomUUID();
        UUID primeira = UUID.randomUUID();
        var uma = new Fato.FalhaDeColeta(CLUBE, fonte, "CBF", 1, "timeout", primeira);
        var tres = new Fato.FalhaDeColeta(CLUBE, fonte, "CBF", 3, "HTTP 503", primeira);
        assertThat(uma.chave()).isEqualTo(tres.chave());
        assertThat(uma.atletaId()).isNull();
        assertThat(uma.mensagem())
                .startsWith("A última coleta falhou depois de todas as tentativas. Último erro: timeout.");
        assertThat(tres.mensagem()).startsWith("3 coletas seguidas falharam");
        assertThat(new Fato.FalhaDeColeta(CLUBE, fonte, "CBF", 1, null, primeira).mensagem())
                .doesNotContain("Último erro");
    }

    @Test
    void conflitoTemAMesmaChaveParaOsMesmosValoresEmQualquerOrdem() {
        UUID partida = UUID.randomUUID();
        var a = new Fato.FontesEmConflito(CLUBE, partida, "A x B", "placar", List.of("F1: 1x0", "F2: 2x0"));
        var b = new Fato.FontesEmConflito(CLUBE, partida, "A x B", "placar", List.of("F2: 2x0", "F1: 1x0"));
        var outro = new Fato.FontesEmConflito(CLUBE, partida, "A x B", "placar", List.of("F1: 1x0", "F2: 3x0"));
        assertThat(a.chave()).isEqualTo(b.chave()).isNotEqualTo(outro.chave());
        assertThat(a.mensagem()).isEqualTo("A x B. F1: 1x0; F2: 2x0. Confira antes de usar o dado.");
    }

    @Test
    void textoLongoECortado() {
        String longo = "x".repeat(2000);
        var fato = new Fato.FadigaElevada(CLUBE, UUID.randomUUID(), longo, true, List.of(longo), UUID.randomUUID());
        assertThat(fato.titulo()).hasSize(Fato.TITULO_MAXIMO).endsWith("…");
        assertThat(fato.mensagem()).hasSize(Fato.MENSAGEM_MAXIMA);
    }

    @Test
    void tabelaDivergenteEConflitoDeFontesComOsTimesDaDiferenca() {
        var competicao = UUID.randomUUID();
        var diferencas = List.of("A: 1º", "B: 2º", "C: 3º", "D: 4º", "E: 5º", "F: 6º", "G: 7º");
        var fato = new Fato.TabelaDivergente(CLUBE, competicao, "Brasileirão 2026", "API", diferencas, "abc");
        assertThat(fato.tipo()).isEqualTo(TipoAlerta.FONTES_EM_CONFLITO);
        assertThat(fato.chave()).isEqualTo("TABELA:" + competicao + ":abc");
        assertThat(fato.titulo()).isEqualTo("Fontes em conflito: classificação de Brasileirão 2026");
        assertThat(fato.mensagem())
                .startsWith("A tabela calculada difere da oficial (API): A: 1º; B: 2º")
                .contains("E: 5º; e mais 2 times.");
    }

    @Test
    void fatosEmConflitoComOQueCadaFonteDiz() {
        var fato = new Fato.FatosEmConflito(
                CLUBE, "disponibilidade:atleta:1", "situação de Diego", List.of("B: disponível", "A: indisponível"));
        var mesmaCoisa = new Fato.FatosEmConflito(
                CLUBE, "disponibilidade:atleta:1", "situação de Diego", List.of("A: indisponível", "B: disponível"));
        assertThat(fato.tipo()).isEqualTo(TipoAlerta.FONTES_EM_CONFLITO);
        assertThat(fato.chave()).startsWith("FATO:").isEqualTo(mesmaCoisa.chave());
        assertThat(fato.titulo()).isEqualTo("Fontes em conflito: situação de Diego");
        assertThat(fato.mensagem())
                .isEqualTo("B: disponível; A: indisponível. Confira em Fatos verificados antes de usar o dado.");
    }
}
