package br.com.gestaofutebol.adversario.adaptadores.mensageria;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavelAlterada;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPendente;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPublicado;
import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Eventos do adversário (relatório automático e escalação provável) que vão para a fila (ADR 0010). */
@Configuration(proxyBeanMethods = false)
class MensagensDoAdversario {

    @Bean
    TipoDeMensagem mensagemRelatorioAutomaticoPublicado() {
        return new TipoDeMensagem(RelatorioAutomaticoPublicado.NOME, RelatorioAutomaticoPublicado.class);
    }

    @Bean
    TipoDeMensagem mensagemRelatorioAutomaticoPendente() {
        return new TipoDeMensagem(RelatorioAutomaticoPendente.NOME, RelatorioAutomaticoPendente.class);
    }

    @Bean
    TipoDeMensagem mensagemEscalacaoProvavelAlterada() {
        return new TipoDeMensagem(EscalacaoProvavelAlterada.NOME, EscalacaoProvavelAlterada.class);
    }
}
