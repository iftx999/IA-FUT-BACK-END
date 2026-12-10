package br.com.gestaofutebol.verificacao.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import br.com.gestaofutebol.verificacao.dominio.FatosEmConflito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Eventos que a verificação publica na fila (ADR 0010). */
@Configuration(proxyBeanMethods = false)
class MensagensDaVerificacao {

    @Bean
    TipoDeMensagem mensagemFatosEmConflito() {
        return new TipoDeMensagem(FatosEmConflito.NOME, FatosEmConflito.class);
    }
}
