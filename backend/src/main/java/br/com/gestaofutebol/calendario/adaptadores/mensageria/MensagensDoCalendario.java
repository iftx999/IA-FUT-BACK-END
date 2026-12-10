package br.com.gestaofutebol.calendario.adaptadores.mensageria;

import br.com.gestaofutebol.calendario.dominio.TabelaDivergente;
import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Eventos que o calendário publica na fila (ADR 0010). */
@Configuration(proxyBeanMethods = false)
class MensagensDoCalendario {

    @Bean
    TipoDeMensagem mensagemTabelaDivergente() {
        return new TipoDeMensagem(TabelaDivergente.NOME, TabelaDivergente.class);
    }
}
