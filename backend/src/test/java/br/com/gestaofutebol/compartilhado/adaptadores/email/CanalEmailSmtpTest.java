package br.com.gestaofutebol.compartilhado.adaptadores.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class CanalEmailSmtpTest {

    private final ApplicationContextRunner aplicacao = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
            .withBean(CanalEmailSmtp.class)
            .withPropertyValues("gf.alertas.email.remetente=alertas@teste.dev");

    @Test
    void semServidorOCanalFicaIndisponivel() {
        aplicacao.run(
                c -> assertThat(c.getBean(CanalEmailSmtp.class).disponivel()).isFalse());
    }

    @Test
    void servidorVazioNoArquivoDeAmbienteValeComoSemServidor() {
        aplicacao
                .withPropertyValues("spring.mail.host=")
                .run(c ->
                        assertThat(c.getBean(CanalEmailSmtp.class).disponivel()).isFalse());
    }

    @Test
    void comServidorOCanalFicaDisponivel() {
        aplicacao
                .withPropertyValues("spring.mail.host=smtp.teste.dev")
                .run(c ->
                        assertThat(c.getBean(CanalEmailSmtp.class).disponivel()).isTrue());
    }
}
