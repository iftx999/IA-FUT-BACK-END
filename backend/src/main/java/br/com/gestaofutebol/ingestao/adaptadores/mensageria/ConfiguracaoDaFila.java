package br.com.gestaofutebol.ingestao.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import br.com.gestaofutebol.ingestao.aplicacao.ExecutorDeConector;
import br.com.gestaofutebol.ingestao.aplicacao.PropriedadesDaIngestao;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ColetaFalhou;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia no RabbitMQ (ADR 0008). Eventos de coleta saem na exchange {@value #EXCHANGE}:
 *
 * <ul>
 *   <li>{@value #CHAVE_CONCLUIDA} vai para {@value #FILA_COLETAS}, lida pelos processadores;
 *   <li>{@value #CHAVE_FALHOU} vai para a fila de falhas {@value #FILA_FALHAS}, lida pelos alertas
 *       (falha de coleta, T018);
 *   <li>{@value #CHAVE_CONFLITO} vai para {@value #FILA_CONFLITOS}, lida pelos alertas (fontes em
 *       conflito, T018), e para {@value #FILA_CONFLITOS_REVISAO}, que guarda o conflito para o painel do
 *       analista (T019). O conflito também chega pela exchange {@value #EXCHANGE_EVENTOS}, quando sai pela
 *       caixa de saída (lançamento manual diferente da fonte, T015).
 * </ul>
 *
 * Mensagem que um consumidor não consegue processar depois das novas tentativas vai, pela exchange
 * {@value #EXCHANGE_MORTAS}, para a fila de mensagens mortas da fila de origem ({@code <fila>.dlq}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDaIngestao.class)
class ConfiguracaoDaFila {

    static final String EXCHANGE = "gf.ingestao";
    static final String EXCHANGE_MORTAS = "gf.ingestao.mortas";
    static final String CHAVE_CONCLUIDA = "coleta.concluida";
    static final String CHAVE_FALHOU = "coleta.falhou";
    static final String CHAVE_CONFLITO = ConflitoDeFontes.NOME;
    /** Exchange da caixa de saída (ADR 0010): por onde sai o conflito detectado na importação (T015). */
    static final String EXCHANGE_EVENTOS = "gf.eventos";

    static final String FILA_COLETAS = "gf.ingestao.coletas";
    static final String FILA_FALHAS = "gf.ingestao.falhas";
    static final String FILA_CONFLITOS = "gf.ingestao.conflitos";
    static final String FILA_CONFLITOS_REVISAO = "gf.ingestao.conflitos.revisao";
    static final String SUFIXO_MORTAS = ".dlq";

    @Bean
    TopicExchange exchangeDaIngestao() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    DirectExchange exchangeDeMensagensMortas() {
        return new DirectExchange(EXCHANGE_MORTAS);
    }

    @Bean
    Queue filaDeColetas() {
        return comMortas(FILA_COLETAS);
    }

    @Bean
    Queue filaDeFalhas() {
        return comMortas(FILA_FALHAS);
    }

    @Bean
    Queue filaDeConflitos() {
        return comMortas(FILA_CONFLITOS);
    }

    @Bean
    Queue filaDeConflitosMortas() {
        return QueueBuilder.durable(FILA_CONFLITOS + SUFIXO_MORTAS).build();
    }

    @Bean
    Binding conflitosEntreFontes() {
        return BindingBuilder.bind(filaDeConflitos()).to(exchangeDaIngestao()).with(CHAVE_CONFLITO);
    }

    @Bean
    Binding conflitosEntreFontesPelaCaixaDeSaida() {
        return new Binding(FILA_CONFLITOS, Binding.DestinationType.QUEUE, EXCHANGE_EVENTOS, CHAVE_CONFLITO, null);
    }

    @Bean
    Binding conflitosParaRevisaoPelaCaixaDeSaida() {
        return new Binding(
                FILA_CONFLITOS_REVISAO, Binding.DestinationType.QUEUE, EXCHANGE_EVENTOS, CHAVE_CONFLITO, null);
    }

    @Bean
    Binding conflitosMortos() {
        return BindingBuilder.bind(filaDeConflitosMortas())
                .to(exchangeDeMensagensMortas())
                .with(FILA_CONFLITOS);
    }

    @Bean
    Queue filaDeConflitosParaRevisao() {
        return comMortas(FILA_CONFLITOS_REVISAO);
    }

    @Bean
    Queue filaDeConflitosParaRevisaoMortas() {
        return QueueBuilder.durable(FILA_CONFLITOS_REVISAO + SUFIXO_MORTAS).build();
    }

    @Bean
    Binding conflitosParaRevisao() {
        return BindingBuilder.bind(filaDeConflitosParaRevisao())
                .to(exchangeDaIngestao())
                .with(CHAVE_CONFLITO);
    }

    @Bean
    Binding conflitosParaRevisaoMortos() {
        return BindingBuilder.bind(filaDeConflitosParaRevisaoMortas())
                .to(exchangeDeMensagensMortas())
                .with(FILA_CONFLITOS_REVISAO);
    }

    @Bean
    Queue filaDeColetasMortas() {
        return QueueBuilder.durable(FILA_COLETAS + SUFIXO_MORTAS).build();
    }

    @Bean
    Queue filaDeFalhasMortas() {
        return QueueBuilder.durable(FILA_FALHAS + SUFIXO_MORTAS).build();
    }

    @Bean
    Binding coletasConcluidas() {
        return BindingBuilder.bind(filaDeColetas()).to(exchangeDaIngestao()).with(CHAVE_CONCLUIDA);
    }

    @Bean
    Binding coletasQueFalharam() {
        return BindingBuilder.bind(filaDeFalhas()).to(exchangeDaIngestao()).with(CHAVE_FALHOU);
    }

    @Bean
    Binding coletasMortas() {
        return BindingBuilder.bind(filaDeColetasMortas())
                .to(exchangeDeMensagensMortas())
                .with(FILA_COLETAS);
    }

    @Bean
    Binding falhasMortas() {
        return BindingBuilder.bind(filaDeFalhasMortas())
                .to(exchangeDeMensagensMortas())
                .with(FILA_FALHAS);
    }

    /**
     * Tipos lidos e escritos nas filas da ingestão, por nome estável (o serviço de IA em Python lê as
     * mesmas mensagens). O conversor, comum a todas as filas, fica no módulo compartilhado.
     */
    @Bean
    TipoDeMensagem mensagemColetaConcluida() {
        return new TipoDeMensagem(CHAVE_CONCLUIDA, ColetaConcluida.class);
    }

    @Bean
    TipoDeMensagem mensagemColetaFalhou() {
        return new TipoDeMensagem(CHAVE_FALHOU, ColetaFalhou.class);
    }

    @Bean
    TipoDeMensagem mensagemConflitoDeFontes() {
        return new TipoDeMensagem(CHAVE_CONFLITO, ConflitoDeFontes.class);
    }

    @Bean
    ExecutorDeConector.Espera esperaReal() {
        return ExecutorDeConector.Espera.real();
    }

    private static Queue comMortas(String nome) {
        return QueueBuilder.durable(nome)
                .deadLetterExchange(EXCHANGE_MORTAS)
                .deadLetterRoutingKey(nome)
                .build();
    }
}
