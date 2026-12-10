package br.com.gestaofutebol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * O contrato versionado em {@code docs/api/openapi.json} precisa refletir a API real. O front gera o
 * cliente a partir dele. Para atualizar: {@code ./mvnw verify -Dopenapi.atualizar=true}.
 */
@TesteDeIntegracao
class ContratoOpenApiIT {

    private static final Path CONTRATO = Path.of("..", "docs", "api", "openapi.json");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    @Autowired
    MockMvc mvc;

    @Test
    void contratoVersionadoEstaAtualizado() throws Exception {
        String bruto =
                mvc.perform(get("/api/v1/docs")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String atual = normalizar(bruto);

        if (Boolean.getBoolean("openapi.atualizar")) {
            Files.writeString(CONTRATO, atual, StandardCharsets.UTF_8);
            return;
        }
        assertThat(CONTRATO)
                .as("contrato %s não existe; rode com -Dopenapi.atualizar=true", CONTRATO)
                .exists();
        String versionado = normalizar(Files.readString(CONTRATO, StandardCharsets.UTF_8));
        assertThat(atual)
                .as(
                        "O contrato OpenAPI mudou. Rode ./mvnw verify -Dopenapi.atualizar=true e regenere o cliente do front.")
                .isEqualTo(versionado);
    }

    private static String normalizar(String json) {
        JsonNode arvore = JSON.readTree(json);
        return JSON.writeValueAsString(JSON.treeToValue(arvore, Object.class)) + "\n";
    }
}
