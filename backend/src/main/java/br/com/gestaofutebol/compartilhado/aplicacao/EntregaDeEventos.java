package br.com.gestaofutebol.compartilhado.aplicacao;

/** Entrega ao broker. Só retorna quando ele confirmou a mensagem; senão, lança exceção. */
public interface EntregaDeEventos {

    void entregar(SaidaDeEventos.EventoGravado evento);
}
