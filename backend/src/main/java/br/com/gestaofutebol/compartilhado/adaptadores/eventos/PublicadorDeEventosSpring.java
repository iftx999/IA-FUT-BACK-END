package br.com.gestaofutebol.compartilhado.adaptadores.eventos;

import br.com.gestaofutebol.compartilhado.aplicacao.CaixaDeSaida;
import br.com.gestaofutebol.compartilhado.aplicacao.EventoDeIntegracao;
import br.com.gestaofutebol.compartilhado.aplicacao.PublicadorDeEventos;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Eventos de integração vão também para a caixa de saída (fila); todos circulam no processo. */
@Component
class PublicadorDeEventosSpring implements PublicadorDeEventos {

    private final ApplicationEventPublisher publicador;
    private final CaixaDeSaida caixa;

    PublicadorDeEventosSpring(ApplicationEventPublisher publicador, CaixaDeSaida caixa) {
        this.publicador = publicador;
        this.caixa = caixa;
    }

    @Override
    public void publicar(Object evento) {
        if (evento instanceof EventoDeIntegracao integracao) {
            caixa.gravar(integracao);
        }
        publicador.publishEvent(evento);
    }
}
