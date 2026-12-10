package br.com.gestaofutebol.alertas.adaptadores;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Despacho de e-mail fora da requisição (assíncrono) e agendamento dos e-mails adiados. */
@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableScheduling
class ConfiguracaoDeAlertas {}
