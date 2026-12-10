package br.com.gestaofutebol.adversario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LeituraDeEscalacaoTest {

    @Test
    void le_a_escalacao_completa_com_formacao_grupos_e_sem_o_tecnico() {
        var l = LeituraDeEscalacao.ler(
                "Provável time (4-2-3-1): Rossi; Varela, Léo Ortiz, Léo Pereira e Ayrton Lucas; Erick Pulgar e De la"
                        + " Cruz; Plata ou Bruno Henrique, Arrascaeta e Samuel Lino; Pedro. Técnico: Filipe Luís.");
        assertThat(l.formacao()).isEqualTo("4-2-3-1");
        assertThat(l.nomes())
                .containsExactly(
                        "Rossi",
                        "Varela",
                        "Léo Ortiz",
                        "Léo Pereira",
                        "Ayrton Lucas",
                        "Erick Pulgar",
                        "De la Cruz",
                        "Plata ou Bruno Henrique",
                        "Arrascaeta",
                        "Samuel Lino",
                        "Pedro");
        assertThat(l.grupos()).containsExactly(1, 4, 2, 3, 1);
        assertThat(l.completa()).isTrue();
        assertThat(l.formacaoPara("4-3-3")).isEqualTo("4-2-3-1");
    }

    @Test
    void sem_formacao_no_texto_usa_a_mais_usada_se_os_grupos_couberem_senao_a_dos_grupos() {
        var l = LeituraDeEscalacao.ler("Ana; Bia, Cida, Duda e Eva; Fabi, Gil, Hana, Ivo e Jota; Kaka");
        assertThat(l.formacao()).isNull();
        assertThat(l.formacaoPara("4-2-3-1")).isEqualTo("4-2-3-1");
        assertThat(l.formacaoPara("4-3-3")).isEqualTo("4-5-1");
        assertThat(l.formacaoPara(null)).isEqualTo("4-5-1");
    }

    @Test
    void formacao_que_contradiz_os_grupos_ou_texto_sem_linhas_nao_ganha_lugar_no_campo() {
        assertThat(LeituraDeEscalacao.ler("4-3-3: Ana; Bia, Cida e Duda; Eva, Fabi, Gil, Hana e Ivo; Jota e Kaka")
                        .formacaoPara(null))
                .isNull();
        assertThat(LeituraDeEscalacao.ler("Ana, Bia, Cida, Duda, Eva, Fabi, Gil, Hana, Ivo, Jota e Kaka")
                        .formacaoPara("4-3-3"))
                .isNull();
    }

    @Test
    void texto_parcial_devolve_so_os_nomes_que_tem() {
        assertThat(LeituraDeEscalacao.ler("O time deve jogar com Pedro").nomes())
                .containsExactly("Pedro");
        assertThat(LeituraDeEscalacao.ler("sem novidades no treino").nomes()).isEmpty();
        assertThat(LeituraDeEscalacao.ler(null).nomes()).isEmpty();
        assertThat(LeituraDeEscalacao.ler("Rossi (Matheus Cunha); Varela").nomes())
                .containsExactly("Rossi", "Varela");
    }

    @ParameterizedTest
    @CsvSource({
        "J. Alonso, Junior Alonso, true",
        "Junior Alonso, J. Alonso, true",
        "ÉVERTON RIBEIRO, Everton Ribeiro, true",
        "Pedro, João Pedro, false",
        "Alonso, Junior Alonso, false",
        "J. Alonso, Pedro Alonso, false",
        "J. Alonso, K. Alonso, false"
    })
    void nomes_de_fontes_diferentes_so_casam_quando_nao_ha_duvida(String a, String b, boolean mesmo) {
        assertThat(NomeDeJogador.mesmo(a, b)).isEqualTo(mesmo);
    }

    @Test
    void nome_abreviado_que_serve_para_dois_nao_casa_com_nenhum() {
        assertThat(NomeDeJogador.achar("J. Silva", List.of("João Silva", "José Silva")))
                .isEmpty();
        assertThat(NomeDeJogador.achar("J. Silva", List.of("João Silva", "Ana Silva")))
                .contains("João Silva");
    }

    @ParameterizedTest
    @CsvSource({"4-3-3", "4-2-3-1", "4-3-1-2", "3-4-1-2", "5-4-1"})
    void desenha_qualquer_formacao_de_dez_jogadores_da_direita_para_a_esquerda(String formacao) {
        var lugares = DesenhoDaFormacao.lugares(formacao);
        assertThat(lugares).hasSize(11).allMatch(l -> l.x() >= 5 && l.x() <= 95 && l.y() >= 5 && l.y() <= 95);
        assertThat(lugares.getFirst().linha()).isEqualTo(LinhaDoCampo.GOLEIRO);
        assertThat(lugares.get(1).x()).isGreaterThan(lugares.get(2).x());
        assertThat(lugares.stream().map(l -> l.x() + ":" + l.y()).distinct()).hasSize(11);
    }

    @ParameterizedTest
    @CsvSource({"4-3-2", "11", "4-4-3", "texto"})
    void formacao_que_nao_fecha_onze_nao_e_desenhada(String formacao) {
        assertThat(DesenhoDaFormacao.lugares(formacao)).isEmpty();
    }
}
