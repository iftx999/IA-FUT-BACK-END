package br.com.gestaofutebol.compartilhado.aplicacao;

/** Porta do canal de e-mail. O WhatsApp tem a própria porta (T031). */
public interface CanalEmail {

    /** Falso quando o ambiente não tem servidor de e-mail configurado. */
    boolean disponivel();

    void enviar(String para, String assunto, String corpo);
}
