package br.com.gestaofutebol.ingestao.adaptadores.rss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.ingestao.dominio.ColetaRecusadaException;
import br.com.gestaofutebol.ingestao.dominio.ContextoDeColeta;
import br.com.gestaofutebol.ingestao.dominio.FonteDados;
import br.com.gestaofutebol.ingestao.dominio.ModoDeUso;
import br.com.gestaofutebol.ingestao.dominio.TipoDeFonte;
import br.com.gestaofutebol.suporte.ServidorDeFeeds;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConectorRssTest {

    private static final ServidorDeFeeds FEEDS = new ServidorDeFeeds();

    private final ConectorRss liberado =
            new ConectorRss(new PropriedadesDoRss(Duration.ofSeconds(2), 4096, Set.of("127.0.0.1")));
    private final ConectorRss semLiberacao = new ConectorRss(new PropriedadesDoRss(Duration.ofSeconds(2), null, null));

    @AfterAll
    static void desligar() {
        FEEDS.close();
    }

    @BeforeEach
    void limpar() {
        FEEDS.limpar();
    }

    @Test
    void reconheceRssEAtomEContaOsItens() throws IOException {
        assertThat(LeitorDeFeed.ler(recurso("noticias.xml"))).hasValueSatisfying(f -> {
            assertThat(f.formato()).isEqualTo("RSS");
            assertThat(f.titulo()).isEqualTo("Jornal do Teste · Futebol");
            assertThat(f.itens()).isEqualTo(2);
        });
        assertThat(LeitorDeFeed.ler(recurso("atom.xml"))).hasValueSatisfying(f -> {
            assertThat(f.formato()).isEqualTo("Atom");
            assertThat(f.itens()).isEqualTo(1);
        });
        assertThat(LeitorDeFeed.ler("<html><body>oi</body></html>".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(LeitorDeFeed.ler("não é xml".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
    }

    @Test
    void naoResolveEntidadeExterna() throws IOException {
        // Com DTD desligado, o documento é recusado ou lido sem expandir a entidade.
        LeitorDeFeed.ler(recurso("xxe.xml"))
                .ifPresent(f -> assertThat(String.valueOf(f.titulo())).doesNotContain("root:"));
    }

    @Test
    void verificaOFeedAoCadastrar() {
        liberado.verificarUrl(FEEDS.url("/rss/noticias.xml"));

        assertThatThrownBy(() -> liberado.verificarUrl(FEEDS.url("/rss/nao-existe.xml")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("HTTP 404");
        FEEDS.responder("/pagina", 200, "text/html", "<html><body>notícias</body></html>");
        assertThatThrownBy(() -> liberado.verificarUrl(FEEDS.url("/pagina")))
                .hasMessageContaining("não devolve um feed");
        FEEDS.responder("/vazio", 200, "application/rss+xml", "<rss><channel><title>x</title></channel></rss>");
        assertThatThrownBy(() -> liberado.verificarUrl(FEEDS.url("/vazio"))).hasMessageContaining("vazio");
        FEEDS.responder("/grande", 200, "application/rss+xml", "<rss>" + "x".repeat(5000) + "</rss>");
        assertThatThrownBy(() -> liberado.verificarUrl(FEEDS.url("/grande"))).hasMessageContaining("KB");
    }

    @Test
    void enderecoInternoSoComLiberacao() {
        assertThatThrownBy(() -> semLiberacao.verificarUrl(FEEDS.url("/rss/noticias.xml")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("interno");
    }

    @Test
    void naoSegueRedirecionamento() {
        FEEDS.responder("/antigo", 301, "text/plain", "");
        assertThatThrownBy(() -> liberado.verificarUrl(FEEDS.url("/antigo"))).hasMessageContaining("redireciona");
    }

    @Test
    void coletaGuardaOFeedComoVeio() throws IOException {
        var dado = liberado.buscar(contexto(FEEDS.url("/rss/noticias.xml")));
        assertThat(dado.conteudo()).isEqualTo(recurso("noticias.xml"));
        assertThat(dado.tipoDeConteudo()).isEqualTo("application/rss+xml");

        FEEDS.responder("/pagina", 200, "text/html", "<html/>");
        assertThatThrownBy(() -> liberado.buscar(contexto(FEEDS.url("/pagina"))))
                .isInstanceOf(ColetaRecusadaException.class);
        FEEDS.responder("/fora", 503, "text/plain", "fora");
        assertThatThrownBy(() -> liberado.buscar(contexto(FEEDS.url("/fora"))))
                .isInstanceOf(IllegalStateException.class);
    }

    private static ContextoDeColeta contexto(String url) {
        var fonte = new FonteDados(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Jornal",
                TipoDeFonte.IMPRENSA,
                url,
                ConectorRss.CODIGO,
                new BigDecimal("0.4"),
                ModoDeUso.SO_ALERTAR,
                true,
                List.of(Duration.ofHours(24)));
        return new ContextoDeColeta(fonte.clubeId(), fonte, null, Duration.ofHours(24));
    }

    private static byte[] recurso(String nome) throws IOException {
        try (InputStream in = ConectorRssTest.class.getResourceAsStream("/rss/" + nome)) {
            return in.readAllBytes();
        }
    }
}
