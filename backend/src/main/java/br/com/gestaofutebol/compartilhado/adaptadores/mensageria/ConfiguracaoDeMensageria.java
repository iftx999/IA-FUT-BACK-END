package br.com.gestaofutebol.compartilhado.adaptadores.mensageria;

import br.com.gestaofutebol.compartilhado.aplicacao.PropriedadesDosEventos;
import br.com.gestaofutebol.compartilhado.aplicacao.TipoDeMensagem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mensageria comum (ADR 0008 e 0010). Os eventos de integração dos módulos saem na exchange
 * {@value #EXCHANGE_EVENTOS}, com o nome do evento como chave de roteamento. O conversor JSON é um só
 * para todas as filas: o tipo vai no cabeçalho {@code __TypeId__} pelo nome estável de cada
 * {@link TipoDeMensagem}, e só os tipos registrados são aceitos na leitura.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropriedadesDosEventos.class)
class ConfiguracaoDeMensageria {

    static final String EXCHANGE_EVENTOS = "gf.eventos";

    @Bean
    TopicExchange exchangeDeEventos() {
        return new TopicExchange(EXCHANGE_EVENTOS);
    }

    @Bean
    MessageConverter conversorJson(List<TipoDeMensagem> tipos, JsonMapper json) {
        Map<String, Class<?>> porNome = new HashMap<>();
        for (TipoDeMensagem t : tipos) {
            Class<?> anterior = porNome.putIfAbsent(t.nome(), t.classe());
            if (anterior != null && anterior != t.classe()) {
                throw new IllegalStateException("tipo de mensagem repetido: " + t.nome());
            }
        }
        var mapeador = new DefaultJacksonJavaTypeMapper();
        mapeador.setIdClassMapping(porNome);
        mapeador.setTrustedPackages(
                porNome.values().stream().map(Class::getPackageName).distinct().toArray(String[]::new));
        var conversor = new JacksonJsonMessageConverter(json);
        conversor.setJavaTypeMapper(mapeador);
        return conversor;
    }
}
