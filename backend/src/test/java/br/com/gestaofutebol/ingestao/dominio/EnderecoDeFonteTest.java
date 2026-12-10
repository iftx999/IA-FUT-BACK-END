package br.com.gestaofutebol.ingestao.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EnderecoDeFonteTest {

    @Test
    void aceitaHttpsPublico() {
        assertThat(EnderecoDeFonte.validar(" https://ge.globo.com/rss/ge/futebol/ ", Set.of())
                        .getHost())
                .isEqualTo("ge.globo.com");
        assertThat(EnderecoDeFonte.validar("http://www.exemplo.com.br/feed.xml", Set.of()))
                .isNotNull();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "ftp://exemplo.com/feed",
                "file:///etc/passwd",
                "javascript:alert(1)",
                "exemplo.com/feed",
                "https://",
                "https://usuario:senha@exemplo.com/feed",
                "https://exemplo .com/feed"
            })
    void recusaEsquemaEstranhoSemHostOuComCredencial(String url) {
        assertThatThrownBy(() -> EnderecoDeFonte.validar(url, Set.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://localhost:8080/x",
                "http://127.0.0.1/x",
                "http://10.0.0.5/x",
                "http://172.16.3.4/x",
                "http://192.168.0.10/x",
                "http://169.254.169.254/latest/meta-data",
                "http://100.64.0.1/x",
                "http://0.0.0.0/x",
                "http://[::1]/x",
                "http://[fd00::1]/x",
                "http://[fe80::1]/x",
                "http://servidor-interno/x",
                "http://banco.internal/x",
                "http://impressora.local/x"
            })
    void recusaEnderecoInterno(String url) {
        assertThatThrownBy(() -> EnderecoDeFonte.validar(url, Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("interno");
    }

    @Test
    void hostLiberadoPassaETamanhoTemLimite() {
        assertThat(EnderecoDeFonte.validar("http://127.0.0.1:9000/rss", Set.of("127.0.0.1")))
                .isNotNull();
        assertThatThrownBy(() -> EnderecoDeFonte.validar("https://a.com/" + "x".repeat(500), Set.of()))
                .hasMessageContaining("500");
        assertThatThrownBy(() -> EnderecoDeFonte.validar("  ", Set.of())).hasMessageContaining("Informe");
    }

    @Test
    void ipPublicoNaoEInterno() {
        assertThat(EnderecoDeFonte.interno("8.8.8.8")).isFalse();
        assertThat(EnderecoDeFonte.interno("172.32.0.1")).isFalse();
        assertThat(EnderecoDeFonte.interno("2001:4860:4860::8888")).isFalse();
    }
}
