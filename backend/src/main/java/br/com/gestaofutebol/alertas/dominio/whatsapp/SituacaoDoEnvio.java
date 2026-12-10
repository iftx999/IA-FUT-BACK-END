package br.com.gestaofutebol.alertas.dominio.whatsapp;

/** Vida de uma mensagem do WhatsApp. */
public enum SituacaoDoEnvio {
    PENDENTE,
    /** O provedor aceitou. Ainda pode falhar na entrega. */
    ENVIADO,
    ENTREGUE,
    LIDO,
    FALHOU,
    /** O limite diário do clube acabou. Não sai depois. */
    BLOQUEADO,
    /** O usuário saiu do canal, desligou o tipo ou foi desativado antes do envio. */
    CANCELADO;

    /** Retornos do provedor chegam fora de ordem: só vale o que avança. */
    public boolean podeVirar(SituacaoDoEnvio nova) {
        return switch (nova) {
            case ENTREGUE -> this == ENVIADO;
            case LIDO -> this == ENVIADO || this == ENTREGUE;
            case FALHOU -> this == ENVIADO;
            default -> false;
        };
    }
}
