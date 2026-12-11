package br.com.gestaofutebol.privacidade.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param prazoDoPedidoDias dias corridos para responder ao atleta, contados da data em que o pedido chegou */
@ConfigurationProperties("gf.privacidade")
public record PropriedadesDaPrivacidade(int prazoDoPedidoDias) {

    public PropriedadesDaPrivacidade {
        if (prazoDoPedidoDias < 1) {
            throw new IllegalArgumentException("gf.privacidade.prazo-do-pedido-dias precisa ser 1 ou mais");
        }
    }
}
