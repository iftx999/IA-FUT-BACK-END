package br.com.gestaofutebol.verificacao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UrlPublicaTest {

    @ParameterizedTest
    @CsvSource({
        "https://v3.football.api-sports.io/fixtures?league=71&apikey=SEGREDO, https://v3.football.api-sports.io/fixtures",
        "https://usuario:senha@fonte.teste/rodada#topo, https://fonte.teste/rodada",
        "HTTPS://Fonte.Teste:8443/a/b?token=x, https://fonte.teste:8443/a/b",
        "http://fonte.teste, http://fonte.teste",
    })
    void tiraQueryCredenciaisEFragmento(String original, String publica) {
        assertThat(UrlPublica.de(original)).contains(publica);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ftp://fonte.teste/arquivo", "file:///etc/passwd", "não é url", "/caminho/relativo"})
    void naoMostraOQueNaoEPaginaWeb(String url) {
        assertThat(UrlPublica.de(url)).isEmpty();
    }

    @Test
    void urlLongaDemaisNaoEMostrada() {
        assertThat(UrlPublica.de("https://fonte.teste/" + "a".repeat(600))).isEmpty();
    }
}
