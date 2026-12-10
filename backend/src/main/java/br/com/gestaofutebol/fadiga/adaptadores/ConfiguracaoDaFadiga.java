package br.com.gestaofutebol.fadiga.adaptadores;

import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import br.com.gestaofutebol.fadiga.aplicacao.PropriedadesDaFadiga;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDaFadiga.class)
class ConfiguracaoDaFadiga {

    /** Evento que a fadiga publica na fila (ADR 0010). */
    @Bean
    TipoDeMensagem mensagemFadigaAlterada() {
        return new TipoDeMensagem(FadigaAlterada.NOME, FadigaAlterada.class);
    }
}
