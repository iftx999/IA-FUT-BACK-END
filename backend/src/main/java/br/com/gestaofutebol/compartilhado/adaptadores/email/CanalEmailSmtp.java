package br.com.gestaofutebol.compartilhado.adaptadores.email;

import br.com.gestaofutebol.compartilhado.aplicacao.CanalEmail;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * E-mail por SMTP (spring.mail.*). Sem {@code spring.mail.host}, ou com ele vazio,
 * o canal fica indisponível: os alertas vão só para o painel
 * e não há convite nem recuperação de senha.
 */
@Component
class CanalEmailSmtp implements CanalEmail {

    private final JavaMailSender remetente;
    private final String de;

    CanalEmailSmtp(
            ObjectProvider<JavaMailSender> remetente,
            @Value("${spring.mail.host:}") String servidor,
            @Value("${gf.alertas.email.remetente}") String de) {
        // Com a variável presente e vazia, o Spring cria o remetente mesmo assim, apontando para localhost.
        this.remetente = servidor.isBlank() ? null : remetente.getIfAvailable();
        this.de = de;
    }

    @Override
    public boolean disponivel() {
        return remetente != null;
    }

    @Override
    public void enviar(String para, String assunto, String corpo) {
        if (remetente == null) {
            throw new IllegalStateException("canal de e-mail indisponível");
        }
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(de);
        mensagem.setTo(para);
        mensagem.setSubject(assunto);
        mensagem.setText(corpo);
        remetente.send(mensagem);
    }
}
