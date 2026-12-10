package br.com.gestaofutebol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Sobe o contexto completo com PostgreSQL real (Testcontainers) e aplica as migrações. */
@TesteDeIntegracao
class AplicacaoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    Flyway flyway;

    @Test
    void aplicaAsMigracoesNoPostgres() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void endpointDeSaudeResponde200() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void contratoOpenApiEstaExposto() throws Exception {
        mvc.perform(get("/api/v1/docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("Gestão de Futebol com IA"));
    }

    @Test
    void erroUsaProblemDetailsECorrelacao() throws Exception {
        mvc.perform(get("/api/v1/qualquer-recurso").header("X-Correlation-Id", "abc-123"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(header().string("X-Correlation-Id", "abc-123"));
    }

    @Test
    void geraCorrelacaoQuandoCabecalhoInvalido() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Correlation-Id", "<script>"))
                .andExpect(header().string("X-Correlation-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }
}
