package br.com.gestaofutebol.ia;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.ia.dominio.FatosExtraidos;
import br.com.gestaofutebol.ia.dominio.PedidoDeExtracao;
import br.com.gestaofutebol.ia.dominio.PedidoDeRelatorio;
import br.com.gestaofutebol.ia.dominio.RelatorioRedigido;
import br.com.gestaofutebol.ia.dominio.SaudeDaIa;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Back-end e serviço de IA concordam com o contrato versionado ({@code docs/api/ia-service.openapi.json},
 * gerado e conferido pelos testes do serviço). Cada record tem exatamente os campos do esquema; nos de
 * resposta, todo campo é obrigatório.
 */
class ContratoDoServicoDeIaTest {

    private static final JsonNode ESQUEMAS = carregar().path("components").path("schemas");

    static java.util.stream.Stream<Arguments> pares() {
        return java.util.stream.Stream.of(
                Arguments.of(PedidoDeExtracao.class, "ExtracaoRequisicao", false),
                Arguments.of(PedidoDeExtracao.FonteDoTexto.class, "FonteDoTexto", false),
                Arguments.of(FatosExtraidos.class, "ExtracaoResposta", true),
                Arguments.of(FatosExtraidos.FatoExtraido.class, "FatoExtraido", true),
                Arguments.of(PedidoDeRelatorio.class, "RelatorioRequisicao", false),
                Arguments.of(PedidoDeRelatorio.SecaoDoPedido.class, "SecaoDoPedido", false),
                Arguments.of(PedidoDeRelatorio.ItemDoDossie.class, "ItemDoDossie", false),
                Arguments.of(RelatorioRedigido.class, "RelatorioResposta", true),
                Arguments.of(RelatorioRedigido.Secao.class, "Secao", true),
                Arguments.of(RelatorioRedigido.Paragrafo.class, "Paragrafo", true),
                Arguments.of(SaudeDaIa.class, "SaudeResposta", true));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("pares")
    void recordTemOsCamposDoEsquema(Class<? extends Record> tipo, String esquema, boolean resposta) {
        JsonNode no = ESQUEMAS.path(esquema);
        assertThat(no.isMissingNode()).as("esquema %s no contrato", esquema).isFalse();
        Set<String> doContrato = new HashSet<>(no.path("properties").propertyNames());
        Set<String> doRecord =
                Arrays.stream(tipo.getRecordComponents()).map(c -> c.getName()).collect(Collectors.toSet());
        assertThat(doRecord).as("campos de %s", tipo.getSimpleName()).isEqualTo(doContrato);
        Set<String> obrigatorios = new HashSet<>();
        no.path("required").forEach(r -> obrigatorios.add(r.asString()));
        if (resposta) {
            assertThat(obrigatorios)
                    .as("todo campo de %s é obrigatório", esquema)
                    .isEqualTo(doContrato);
        }
    }

    private static JsonNode carregar() {
        try {
            return JsonMapper.builder()
                    .build()
                    .readTree(Files.readString(Path.of("..", "docs", "api", "ia-service.openapi.json")));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("contrato do serviço de IA não encontrado", e);
        }
    }
}
