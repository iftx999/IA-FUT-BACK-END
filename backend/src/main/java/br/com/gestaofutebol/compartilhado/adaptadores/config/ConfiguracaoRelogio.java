package br.com.gestaofutebol.compartilhado.adaptadores.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoRelogio {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
