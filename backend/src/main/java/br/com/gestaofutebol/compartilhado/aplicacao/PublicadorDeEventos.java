package br.com.gestaofutebol.compartilhado.aplicacao;

/**
 * Publica eventos de domínio dentro do processo. Ouvintes que dependem do dado gravado devem reagir
 * só depois do commit ({@code @TransactionalEventListener}). Um {@link EventoDeIntegracao} também vai
 * para a fila, pela caixa de saída (ADR 0010): publique-o dentro da transação que grava o fato.
 */
public interface PublicadorDeEventos {

    void publicar(Object evento);
}
