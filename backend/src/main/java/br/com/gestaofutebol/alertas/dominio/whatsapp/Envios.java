package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** Porta da fila de mensagens, do registro de entrega e do contador diário. */
public interface Envios {

    void criar(Envio envio);

    void atualizar(Envio envio);

    /** O próximo que já pode sair, travado para este despacho (outro despacho pula). */
    Optional<Envio> proximoDevido(UUID clubeId, Instant agora);

    /** Travado: dois retornos do provedor ao mesmo tempo não se atropelam. */
    Optional<Envio> porIdNoProvedor(UUID clubeId, String idNoProvedor);

    /** Não exige clube no contexto. */
    Optional<UUID> clubeDoEnvio(String idNoProvedor);

    /** Não exige clube no contexto. */
    List<UUID> clubesComDevidos(Instant agora);

    /**
     * Conta uma mensagem no dia, se couber no limite. Feito numa instrução só: envios simultâneos nunca
     * passam do limite.
     *
     * @return quantas mensagens o dia tem agora, ou vazio se o limite acabou
     */
    OptionalInt reservar(UUID clubeId, LocalDate dia, int limite);

    /** Devolve a reserva de uma mensagem que o provedor não aceitou. */
    void devolver(UUID clubeId, LocalDate dia);

    int usadas(UUID clubeId, LocalDate dia);

    /** Quantas mensagens mudaram de situação no período, por situação atual. */
    Map<SituacaoDoEnvio, Integer> porSituacao(UUID clubeId, Instant de, Instant ate);
}
