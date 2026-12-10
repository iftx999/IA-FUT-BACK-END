package br.com.gestaofutebol.extracao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.extracao.dominio.ConversaoDeFatos.Ligacao;
import br.com.gestaofutebol.ia.dominio.FatosExtraidos.FatoExtraido;
import br.com.gestaofutebol.verificacao.dominio.TipoDeFato;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversaoDeFatosTest {

    private final TextoColetado texto = new TextoColetado(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            ItemDeTexto.chaveDe("item-1"),
            "https://jornal.teste/1",
            "Título",
            "Corpo",
            Instant.parse("2026-12-06T15:00:00Z"),
            0);

    private static FatoExtraido fato(String tipo, String atleta, String time, String trecho, String certeza) {
        return new FatoExtraido(tipo, atleta, time, "Descrição.", null, trecho, certeza);
    }

    @Test
    void tipos_da_ia_viram_tipos_de_fato() {
        assertThat(ConversaoDeFatos.tipo("LESAO")).contains(TipoDeFato.LESAO_INFORMADA);
        assertThat(ConversaoDeFatos.tipo("SUSPENSAO")).contains(TipoDeFato.SUSPENSAO);
        assertThat(ConversaoDeFatos.tipo("RETORNO")).contains(TipoDeFato.RETORNO);
        assertThat(ConversaoDeFatos.tipo("PROVAVEL_ESCALACAO")).contains(TipoDeFato.PROVAVEL_ESCALACAO);
        assertThat(ConversaoDeFatos.tipo("MUDANCA_TATICA")).contains(TipoDeFato.MUDANCA_TATICA);
        assertThat(ConversaoDeFatos.tipo("OUTRO")).isEmpty();
        assertThat(ConversaoDeFatos.tipo(null)).isEmpty();
    }

    @Test
    void fato_sem_trecho_sem_sujeito_ou_de_tipo_desconhecido_e_descartado() {
        assertThat(ConversaoDeFatos.converter(
                        texto, fato("LESAO", "A", null, "  ", "AFIRMADO"), Ligacao.NENHUMA, "m", "v"))
                .isEmpty();
        assertThat(ConversaoDeFatos.converter(
                        texto, fato("LESAO", null, " ", "t", "AFIRMADO"), Ligacao.NENHUMA, "m", "v"))
                .isEmpty();
        assertThat(ConversaoDeFatos.converter(
                        texto, fato("DUVIDA", "A", null, "t", "AFIRMADO"), Ligacao.NENHUMA, "m", "v"))
                .isEmpty();
    }

    @Test
    void valor_guarda_trecho_curto_origem_e_versao_e_liga_atleta_e_time() {
        UUID time = UUID.randomUUID();
        UUID atleta = UUID.randomUUID();
        var candidato = ConversaoDeFatos.converter(
                        texto,
                        fato("LESAO", " Diego ", "Time", "x".repeat(400), "AFIRMADO"),
                        new Ligacao(time, atleta),
                        "claude-opus-5-5",
                        "extrair-fatos@v2")
                .orElseThrow();

        assertThat(candidato.especulado()).isFalse();
        assertThat(candidato.url()).isEqualTo("https://jornal.teste/1");
        assertThat(candidato.fato().tipo()).isEqualTo(TipoDeFato.LESAO_INFORMADA);
        assertThat(candidato.fato().entidadeId()).isEqualTo(atleta);
        assertThat(candidato.fato().times()).containsExactly(time);
        assertThat(candidato.fato().valor())
                .containsEntry("atleta", "Diego")
                .containsEntry("publicadoEm", "2026-12-06T15:00:00Z")
                .containsEntry("versaoPrompt", "extrair-fatos@v2");
        assertThat(candidato.fato().valor().get("trecho")).hasSize(ConversaoDeFatos.TAMANHO_MAXIMO_TRECHO);
    }

    @Test
    void chave_e_estavel_por_item_tipo_e_nomes_e_especulado_e_marcado() {
        var a = ConversaoDeFatos.converter(
                        texto, fato("LESAO", "Diego", null, "t", "ESPECULADO"), Ligacao.NENHUMA, "m", "v")
                .orElseThrow();
        var b = ConversaoDeFatos.converter(
                        texto, fato("LESAO", "DIEGO", null, "outro", "AFIRMADO"), Ligacao.NENHUMA, "m", "v")
                .orElseThrow();
        var c = ConversaoDeFatos.converter(
                        texto, fato("RETORNO", "Diego", null, "t", "AFIRMADO"), Ligacao.NENHUMA, "m", "v")
                .orElseThrow();

        assertThat(a.especulado()).isTrue();
        assertThat(a.fato().chaveExterna()).isEqualTo(b.fato().chaveExterna()).startsWith(texto.chave());
        assertThat(c.fato().chaveExterna()).isNotEqualTo(a.fato().chaveExterna());
        assertThat(a.fato().chaveExterna()).hasSizeLessThanOrEqualTo(120);
    }
}
