package br.com.gestaofutebol.tatica.adaptadores.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.gestaofutebol.tatica.dominio.Formacao;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class FormacoesEmArquivoTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void arquivoPadraoTrazAsFormacoesDaFase1ComOnzeVagas() {
        List<Formacao> formacoes = FormacoesEmArquivo.ler(new ClassPathResource("tatica/formacoes.json"), json);
        assertThat(formacoes).extracting(Formacao::codigo).contains("4-3-3", "4-4-2", "3-5-2");
        assertThat(formacoes).allSatisfy(f -> {
            assertThat(f.vagas()).hasSize(11);
            assertThat(f.vagas().getFirst().rotulo()).isEqualTo("GOL");
        });
    }

    @Test
    void formacaoNovaEntraSoPelaConfiguracao() {
        StringBuilder vagas = new StringBuilder();
        for (int i = 0; i < 11; i++) {
            vagas.append(i == 0 ? "" : ",").append("{\"rotulo\":\"V%d\",\"x\":%d,\"y\":%d}".formatted(i, i * 9, i * 9));
        }
        String arquivo = "[{\"codigo\":\"5-4-1\",\"nome\":\"5-4-1\",\"vagas\":[" + vagas + "]}]";
        List<Formacao> formacoes =
                FormacoesEmArquivo.ler(new ByteArrayResource(arquivo.getBytes(StandardCharsets.UTF_8)), json);
        assertThat(formacoes).singleElement().extracting(Formacao::codigo).isEqualTo("5-4-1");
    }

    @Test
    void recusaFormacaoRepetidaOuIncompleta() {
        String incompleta = "[{\"codigo\":\"x\",\"nome\":\"x\",\"vagas\":[]}]";
        assertThatThrownBy(() -> FormacoesEmArquivo.ler(
                        new ByteArrayResource(incompleta.getBytes(StandardCharsets.UTF_8)), json))
                .hasStackTraceContaining("11 vagas");
        assertThatThrownBy(() -> FormacoesEmArquivo.ler(new ByteArrayResource("[]".getBytes()), json))
                .hasMessageContaining("nenhuma formação");
    }
}
