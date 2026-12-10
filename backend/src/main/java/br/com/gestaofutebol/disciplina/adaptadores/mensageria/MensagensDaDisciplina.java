package br.com.gestaofutebol.disciplina.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Eventos que a disciplina publica na fila (ADR 0010). */
@Configuration(proxyBeanMethods = false)
class MensagensDaDisciplina {

    @Bean
    TipoDeMensagem mensagemSituacaoDisciplinarAlterada() {
        return new TipoDeMensagem(SituacaoDisciplinarAlterada.NOME, SituacaoDisciplinarAlterada.class);
    }
}
