package br.com.gestaofutebol.alertas.adaptadores;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Despacho de e-mail fora da requisição (assíncrono) e agendamento dos e-mails adiados. */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class ConfiguracaoDeAlertas {

    /** Todas as rotinas agendadas do sistema. O comando de terminal desliga (T038). */
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(name = "gf.agendamentos.ativos", havingValue = "true", matchIfMissing = true)
    static class Agendamentos {}
}
