package br.com.gestaofutebol;

import br.com.gestaofutebol.suporte.CaixaDeEmail;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL real para os testes. O Flyway migra com o superusuário do container; a aplicação
 * conecta com o papel {@code gestao_app}, como em produção, para a RLS ser de fato exercitada.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    public static final String PAPEL_APLICACAO = "gestao_app";

    @Bean
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                .withInitScript("db/papel-aplicacao-teste.sql");
    }

    /** Fila de eventos da ingestão (ADR 0008). */
    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitmq() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.1-management-alpine"));
    }

    /**
     * Servidor de e-mail de teste (SMTP e API HTTP para conferir o que chegou). Nos testes de ponta a ponta o
     * Playwright também lê a caixa: {@code MAILPIT_PORTA_API} fixa a porta dela.
     */
    @Bean
    GenericContainer<?> mailpit() {
        GenericContainer<?> mailpit = new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.27"))
                .withExposedPorts(CaixaDeEmail.PORTA_SMTP, CaixaDeEmail.PORTA_API);
        String porta = System.getenv("MAILPIT_PORTA_API");
        if (porta != null) {
            mailpit.setPortBindings(List.of(porta + ":" + CaixaDeEmail.PORTA_API));
        }
        return mailpit;
    }

    @Bean
    CaixaDeEmail caixaDeEmail(GenericContainer<?> mailpit) {
        return new CaixaDeEmail(mailpit);
    }

    @Bean
    DynamicPropertyRegistrar propriedadesDoEmail(GenericContainer<?> mailpit) {
        return registro -> {
            registro.add("spring.mail.host", mailpit::getHost);
            registro.add("spring.mail.port", () -> mailpit.getMappedPort(CaixaDeEmail.PORTA_SMTP));
        };
    }

    @Bean
    DynamicPropertyRegistrar propriedadesDoBanco(PostgreSQLContainer postgres) {
        return registro -> {
            registro.add("spring.datasource.url", postgres::getJdbcUrl);
            registro.add("spring.datasource.username", () -> PAPEL_APLICACAO);
            registro.add("spring.datasource.password", () -> PAPEL_APLICACAO);
            registro.add("spring.flyway.url", postgres::getJdbcUrl);
            registro.add("spring.flyway.user", postgres::getUsername);
            registro.add("spring.flyway.password", postgres::getPassword);
            registro.add("spring.flyway.placeholders.app_role", () -> PAPEL_APLICACAO);
        };
    }
}
