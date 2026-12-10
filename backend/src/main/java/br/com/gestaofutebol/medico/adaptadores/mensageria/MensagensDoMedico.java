package br.com.gestaofutebol.medico.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import br.com.gestaofutebol.medico.dominio.LesaoAlterada;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Eventos que o departamento médico publica na fila (ADR 0010). Nenhum carrega dado clínico. */
@Configuration(proxyBeanMethods = false)
class MensagensDoMedico {

    @Bean
    TipoDeMensagem mensagemLesaoAlterada() {
        return new TipoDeMensagem(LesaoAlterada.NOME, LesaoAlterada.class);
    }
}
