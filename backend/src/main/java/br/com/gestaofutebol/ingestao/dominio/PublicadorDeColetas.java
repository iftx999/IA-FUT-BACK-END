package br.com.gestaofutebol.ingestao.dominio;

/** Porta da fila de eventos. Só retorna depois que o broker confirmou o recebimento. */
public interface PublicadorDeColetas {

    /** @throws RuntimeException se o broker não confirmou: o evento fica pendente e é republicado */
    void publicar(EventoDeColeta evento);
}
