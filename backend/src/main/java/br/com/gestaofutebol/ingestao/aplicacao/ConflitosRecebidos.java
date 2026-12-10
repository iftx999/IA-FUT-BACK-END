package br.com.gestaofutebol.ingestao.aplicacao;

import br.com.gestaofutebol.compartilhado.aplicacao.ContextoDeClube;
import br.com.gestaofutebol.ingestao.dominio.ConflitoDeFontes;
import br.com.gestaofutebol.ingestao.dominio.ConflitosEmRevisao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Guarda cada conflito de fontes que chega pela fila para o analista decidir no painel (T019). O
 * alerta do mesmo conflito sai pelos alertas (T018), numa fila própria.
 */
@Service
public class ConflitosRecebidos {

    private final ConflitosEmRevisao conflitos;
    private final ContextoDeClube contexto;
    private final TransactionTemplate transacao;

    public ConflitosRecebidos(
            ConflitosEmRevisao conflitos, ContextoDeClube contexto, PlatformTransactionManager transacoes) {
        this.conflitos = conflitos;
        this.contexto = contexto;
        this.transacao = new TransactionTemplate(transacoes);
    }

    /** @return se entrou na fila de revisão (evento ou divergência repetidos não entram) */
    public boolean receber(ConflitoDeFontes conflito) {
        Boolean entrou =
                contexto.executarComo(conflito.clubeId(), () -> transacao.execute(s -> conflitos.registrar(conflito)));
        return Boolean.TRUE.equals(entrou);
    }
}
