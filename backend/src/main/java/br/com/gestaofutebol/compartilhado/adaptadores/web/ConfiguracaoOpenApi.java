package br.com.gestaofutebol.compartilhado.adaptadores.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoOpenApi {

    static final String ESQUEMA_BEARER = "bearer";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Gestão de Futebol com IA")
                        .version("v1")
                        .description("API REST versionada. Erros no formato Problem Details (RFC 9457)."))
                .servers(List.of(new Server().url("/")))
                .components(new Components()
                        .addSecuritySchemes(
                                ESQUEMA_BEARER,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_BEARER));
    }

    /** Todo endpoint declara operationId explícito e único: ele vira o nome da função no cliente gerado. */
    @Bean
    OpenApiCustomizer exigeOperationIdExplicito() {
        return openApi -> openApi.getPaths()
                .forEach((caminho, item) -> item.readOperations().forEach(op -> {
                    if (op.getOperationId() == null || op.getOperationId().matches(".*_\\d+$")) {
                        throw new IllegalStateException("Endpoint sem operationId explícito e único: " + caminho);
                    }
                }));
    }

    /**
     * Convenção: DTOs de saída terminam em "Resposta" e sempre trazem todos os campos. Marcá-los como
     * obrigatórios no contrato deixa o cliente gerado no front sem campos opcionais artificiais.
     */
    @Bean
    OpenApiCustomizer respostasComCamposObrigatorios() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            for (Map.Entry<String, Schema<?>> entrada : schemas(openApi).entrySet()) {
                Schema<?> schema = entrada.getValue();
                if (entrada.getKey().endsWith("Resposta") && schema.getProperties() != null) {
                    schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
                }
            }
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Map<String, Schema<?>> schemas(OpenAPI openApi) {
        return (Map) openApi.getComponents().getSchemas();
    }
}
