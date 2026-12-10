package br.com.gestaofutebol.extracao.adaptadores.feed;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.extracao.dominio.ItemDeTexto;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LeitorDeFeedRssTest {

    private final LeitorDeFeedRss leitor = new LeitorDeFeedRss();

    @Test
    void le_itens_do_rss_com_link_data_e_chave_estavel() throws IOException {
        List<ItemDeTexto> itens = leitor.ler(recurso("/rss/noticias.xml"));

        assertThat(itens).hasSize(2);
        ItemDeTexto primeiro = itens.getFirst();
        assertThat(primeiro.titulo()).isEqualTo("Técnico confirma escalação para domingo");
        assertThat(primeiro.url()).isEqualTo("https://jornal.teste/futebol/1");
        assertThat(primeiro.publicadoEm()).isEqualTo(Instant.parse("2026-12-06T15:00:00Z"));
        assertThat(primeiro.chave()).isEqualTo(ItemDeTexto.chaveDe("https://jornal.teste/futebol/1"));
        assertThat(leitor.ler(recurso("/rss/noticias.xml")))
                .extracting(ItemDeTexto::chave)
                .containsExactlyElementsOf(
                        itens.stream().map(ItemDeTexto::chave).toList());
    }

    @Test
    void le_entradas_do_atom() throws IOException {
        List<ItemDeTexto> itens = leitor.ler(recurso("/rss/atom.xml"));

        assertThat(itens).isNotEmpty().allSatisfy(i -> assertThat(i.titulo()).isNotBlank());
    }

    @Test
    void guid_tem_precedencia_e_o_corpo_mais_longo_vence() {
        String feed = """
                <rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/"><channel>
                <item><title>T</title><link>https://a.b/1</link><guid>id-1</guid>
                <description>Curto.</description>
                <content:encoded><![CDATA[<p>Corpo <b>inteiro</b> da matéria.</p><p>Segundo&nbsp;parágrafo &amp; fim.</p>]]></content:encoded>
                </item></channel></rss>
                """;

        ItemDeTexto item = leitor.ler(feed.getBytes(StandardCharsets.UTF_8)).getFirst();

        assertThat(item.chave()).isEqualTo(ItemDeTexto.chaveDe("id-1"));
        assertThat(item.texto()).isEqualTo("Corpo inteiro da matéria.\nSegundo parágrafo & fim.");
    }

    @Test
    void entidade_externa_nao_e_resolvida_e_conteudo_invalido_nao_quebra() throws IOException {
        assertThat(leitor.ler(recurso("/rss/xxe.xml")))
                .allSatisfy(i -> assertThat(i.texto() + i.titulo()).doesNotContain("root:"));
        assertThat(leitor.ler("<html>não é feed".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(leitor.ler(new byte[0])).isEmpty();
    }

    @Test
    void item_sem_titulo_nem_texto_e_ignorado() {
        String feed = "<rss><channel><item><link>https://a.b/1</link></item>"
                + "<item><title>Com título</title></item></channel></rss>";

        assertThat(leitor.ler(feed.getBytes(StandardCharsets.UTF_8)))
                .extracting(ItemDeTexto::titulo)
                .containsExactly("Com título");
    }

    @Test
    void texto_simples_decodifica_entidades_numericas() {
        assertThat(LeitorDeFeedRss.textoSimples("Gr&#234;mio &#x26; S&atilde;o"))
                .isEqualTo("Grêmio & S&atilde;o");
        assertThat(LeitorDeFeedRss.data("2026-12-06T12:00:00-03:00")).isEqualTo(Instant.parse("2026-12-06T15:00:00Z"));
        assertThat(LeitorDeFeedRss.data("ontem")).isNull();
    }

    private static byte[] recurso(String caminho) throws IOException {
        try (InputStream in = LeitorDeFeedRssTest.class.getResourceAsStream(caminho)) {
            return in.readAllBytes();
        }
    }
}
