package br.com.gestaofutebol.compartilhado.adaptadores.persistencia;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
class ConfiguracaoDeTransacao {

    @Bean
    PlatformTransactionManager transactionManager(EntityManagerFactory fabrica, ContextoDeClube contexto) {
        return new GerenciadorDeTransacaoComClube(fabrica, contexto);
    }
}
