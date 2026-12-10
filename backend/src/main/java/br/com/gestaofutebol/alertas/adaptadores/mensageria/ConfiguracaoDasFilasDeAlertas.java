package br.com.gestaofutebol.alertas.adaptadores.mensageria;

import br.com.gestaofutebol.adversario.dominio.EscalacaoProvavelAlterada;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPendente;
import br.com.gestaofutebol.adversario.dominio.RelatorioAutomaticoPublicado;
import br.com.gestaofutebol.calendario.dominio.TabelaDivergente;
import br.com.gestaofutebol.disciplina.dominio.SituacaoDisciplinarAlterada;
import br.com.gestaofutebol.fadiga.dominio.FadigaAlterada;
import br.com.gestaofutebol.medico.dominio.LesaoAlterada;
import br.com.gestaofutebol.verificacao.dominio.FatosEmConflito;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Filas dos alertas (ADR 0010). {@value #FILA_EVENTOS} recebe, da exchange {@code gf.eventos}, os
 * eventos que podem virar alerta. As falhas e os conflitos de coleta vêm das filas da ingestão
 * ({@value #FILA_FALHAS_DE_COLETA} e {@value #FILA_CONFLITOS}). Mensagem que não dá para processar
 * depois das novas tentativas vai para {@code <fila>.dlq}.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracaoDasFilasDeAlertas {

    static final String FILA_EVENTOS = "gf.alertas.eventos";
    static final String FILA_FALHAS_DE_COLETA = "gf.ingestao.falhas";
    static final String FILA_CONFLITOS = "gf.ingestao.conflitos";
    private static final String EXCHANGE_EVENTOS = "gf.eventos";
    private static final String EXCHANGE_MORTAS = "gf.alertas.mortas";

    @Bean
    Declarables filasDosAlertas() {
        var eventos = new TopicExchange(EXCHANGE_EVENTOS);
        var mortas = new DirectExchange(EXCHANGE_MORTAS);
        Queue fila = QueueBuilder.durable(FILA_EVENTOS)
                .deadLetterExchange(EXCHANGE_MORTAS)
                .deadLetterRoutingKey(FILA_EVENTOS)
                .build();
        Queue filaMortas = QueueBuilder.durable(FILA_EVENTOS + ".dlq").build();
        Binding[] ligacoes = {
            BindingBuilder.bind(fila).to(eventos).with(SituacaoDisciplinarAlterada.NOME),
            BindingBuilder.bind(fila).to(eventos).with(LesaoAlterada.NOME),
            BindingBuilder.bind(fila).to(eventos).with(FadigaAlterada.NOME),
            BindingBuilder.bind(fila).to(eventos).with(TabelaDivergente.NOME),
            BindingBuilder.bind(fila).to(eventos).with(FatosEmConflito.NOME),
            BindingBuilder.bind(fila).to(eventos).with(RelatorioAutomaticoPublicado.NOME),
            BindingBuilder.bind(fila).to(eventos).with(RelatorioAutomaticoPendente.NOME),
            BindingBuilder.bind(fila).to(eventos).with(EscalacaoProvavelAlterada.NOME),
            BindingBuilder.bind(filaMortas).to(mortas).with(FILA_EVENTOS)
        };
        var declaracoes = new java.util.ArrayList<org.springframework.amqp.core.Declarable>();
        declaracoes.add(eventos);
        declaracoes.add(mortas);
        declaracoes.add(fila);
        declaracoes.add(filaMortas);
        declaracoes.addAll(java.util.List.of(ligacoes));
        return new Declarables(declaracoes);
    }
}
