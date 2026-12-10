package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.compartilhado.aplicacao.EventosProcessados;
import br.com.gestaofutebol.ingestao.dominio.ColetaConcluida;
import br.com.gestaofutebol.ingestao.dominio.ProcessadorDeColeta;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Entrega cada {@link ColetaConcluida} a todos os processadores, cada um na própria transação e no
 * contexto do clube do evento. Um processador que já viu o evento é pulado, então reprocessar a
 * mensagem não duplica dado. Uma exceção volta para a fila, que tenta de novo e, esgotadas as
 * tentativas, manda a mensagem para a fila de mensagens mortas.
 */
@Service
public class DistribuidorDeColetas {

    private final List<ProcessadorDeColeta> processadores;
    private final EventosProcessados processados;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    public DistribuidorDeColetas(
            List<ProcessadorDeColeta> processadores,
            EventosProcessados processados,
            ContextoDeClube contexto,
            PlatformTransactionManager transacoes) {
        this.processadores = List.copyOf(processadores);
        this.processados = processados;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Todos os processadores já viram o evento da coleta (o id do evento de coleta é o da coleta). Usado
     * pelo relatório automático (T026) para esperar os textos e resultados da coleta que disparou.
     */
    public boolean processada(UUID clubeId, UUID eventoId) {
        Boolean todos = contexto.executarComo(
                clubeId,
                () -> transacao.execute(
                        s -> processadores.stream().allMatch(p -> processados.processado(p.nome(), eventoId))));
        return Boolean.TRUE.equals(todos);
    }

    /** @return quantos processadores trabalharam (0 = evento repetido) */
    public int distribuir(ColetaConcluida evento) {
        int trabalharam = 0;
        for (ProcessadorDeColeta processador : processadores) {
            Boolean novo = contexto.executarComo(
                    evento.clubeId(),
                    () -> transacao.execute(s -> {
                        if (!processados.registrar(processador.nome(), evento.eventoId(), evento.clubeId())) {
                            return false;
                        }
                        processador.processar(evento);
                        return true;
                    }));
            if (Boolean.TRUE.equals(novo)) {
                trabalharam++;
            }
        }
        return trabalharam;
    }
}
