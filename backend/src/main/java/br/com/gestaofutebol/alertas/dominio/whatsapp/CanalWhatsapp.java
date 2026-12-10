package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.util.List;

/**
 * Porta do provedor de WhatsApp (T031, ADR 0016). Trocar de provedor é trocar o adaptador: o motor de
 * alertas, o consentimento e o limite não mudam.
 */
public interface CanalWhatsapp {

    /** Falso quando o ambiente não tem o provedor configurado. */
    boolean disponivel();

    /**
     * Manda uma mensagem a partir de um modelo aprovado.
     *
     * @return identificador da mensagem no provedor
     * @throws FalhaNoWhatsappException se o provedor recusou ou não respondeu
     */
    String enviar(Mensagem mensagem);

    /**
     * @param parametros textos do corpo, na ordem {{1}}, {{2}}...
     * @param botao complemento do endereço do botão, ou nulo se o modelo não tem botão
     */
    record Mensagem(Telefone para, String modelo, List<String> parametros, String botao) {
        public Mensagem {
            parametros = List.copyOf(parametros);
        }

        /** Sem os parâmetros: eles trazem nome de atleta ou o código de confirmação. */
        @Override
        public String toString() {
            return "Mensagem[para=" + para + ", modelo=" + modelo + "]";
        }
    }
}
