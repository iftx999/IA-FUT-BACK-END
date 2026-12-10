package br.com.gestaofutebol;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.gestaofutebol.clube.dominio.Serie;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube;
import br.com.gestaofutebol.identidade.aplicacao.CadastroDeClube.Pedido;
import br.com.gestaofutebol.suporte.Cenario;
import br.com.gestaofutebol.suporte.TesteDeIntegracao;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

/** A aplicação sobe do mesmo jeito que no comando criar-clube (T038): sem web, rotinas nem filas. */
@TesteDeIntegracao
class ComandoDeTerminalIT {

    private static final String[] CONEXOES = {
        "spring.datasource.url",
        "spring.datasource.username",
        "spring.datasource.password",
        "spring.flyway.url",
        "spring.flyway.user",
        "spring.flyway.password",
        "spring.flyway.placeholders.app_role",
        "gf.seguranca.jwt.segredo"
    };

    @Autowired
    Environment ambiente;

    @Autowired
    Cenario cenario;

    @Test
    void criaOClubeSemServidorSemRotinasESemConsumirFilas() {
        List<String> propriedades = new ArrayList<>(Stream.of(CONEXOES)
                .map(nome -> "--" + nome + "=" + ambiente.getRequiredProperty(nome))
                .toList());
        Stream.of(BackendApplication.SO_O_COMANDO).forEach(p -> propriedades.add("--" + p));
        // Broker inalcançável: o comando não pode depender dele.
        propriedades.add("--spring.rabbitmq.port=1");

        try (var contexto = BackendApplication.semServidor(propriedades.toArray(String[]::new))) {
            assertThat(contexto).isNotInstanceOf(WebServerApplicationContext.class);
            assertThat(contexto.getBeansOfType(ScheduledAnnotationBeanPostProcessor.class))
                    .isEmpty();
            assertThat(contexto.getBean(RabbitListenerEndpointRegistry.class).isRunning())
                    .isFalse();

            String time = cenario.novoTime().nome();
            var criado = contexto.getBean(CadastroDeClube.class)
                    .criar(new Pedido(time, null, null, Serie.A, "Ana", UUID.randomUUID() + "@teste.dev"));
            assertThat(criado.nome()).isEqualTo(time);
            assertThat(criado.emailEnviado())
                    .as("sem servidor de e-mail, o link sai no terminal")
                    .isFalse();
        }
    }
}
