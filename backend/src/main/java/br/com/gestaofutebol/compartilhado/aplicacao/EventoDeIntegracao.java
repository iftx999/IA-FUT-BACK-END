package br.com.gestaofutebol.compartilhado.aplicacao;

import java.util.UUID;

/**
 * Evento que sai do processo pela fila (ADR 0010). Publicado com {@link PublicadorDeEventos}, é
 * gravado na caixa de saída na mesma transação de quem o produziu e entregue ao broker depois do
 * commit: o evento existe se e só se o fato existe. Não carrega dado clínico.
 */
public interface EventoDeIntegracao {

    UUID clubeId();

    /**
     * Nome estável (chave de roteamento e tipo da mensagem), por exemplo {@code medico.lesao-alterada}.
     * Precisa estar registrado como {@link TipoDeMensagem}.
     */
    String nomeDoEvento();
}
