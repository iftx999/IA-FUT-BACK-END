package br.com.gestaofutebol.ingestao.dominio;

/**
 * Consumidor de coletas concluídas (extração, verificação: T013 em diante). Cada processador roda
 * na própria transação, no contexto do clube do evento, e vê cada evento uma vez só: o registro em
 * {@link EventosProcessados} e o trabalho do processador são gravados juntos.
 */
public interface ProcessadorDeColeta {

    /** Nome estável, gravado em {@code evento_processado.consumidor}. Não mude depois de publicado. */
    String nome();

    void processar(ColetaConcluida evento);
}
