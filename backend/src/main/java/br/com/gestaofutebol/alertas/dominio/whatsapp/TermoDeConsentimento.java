package br.com.gestaofutebol.alertas.dominio.whatsapp;

/**
 * Texto que o usuário aceita ao ligar o WhatsApp. Mudou o texto, suba a {@link #VERSAO}: cada consentimento
 * guarda a versão aceita. Texto a validar com o jurídico do clube.
 */
public final class TermoDeConsentimento {

    public static final int VERSAO = 1;

    public static final String TEXTO = "Autorizo o envio, para o meu WhatsApp, dos alertas que eu escolher nesta tela."
            + " As mensagens passam pelo WhatsApp (Meta). Alerta de lesão traz só a disponibilidade do atleta e a"
            + " previsão de retorno. Posso sair a qualquer momento, por esta tela ou respondendo SAIR.";

    private TermoDeConsentimento() {}
}
