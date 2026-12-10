package br.com.gestaofutebol.alertas.aplicacao;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Regras do canal (T031), todas em aberto até o clube decidir. O acesso ao provedor fica em
 * {@code gf.alertas.whatsapp.provedor}.
 *
 * @param limiteDiario mensagens por clube e por dia, contando os códigos de confirmação
 * @param avisoDoLimite parte do limite (0 a 1) em que o gestor é avisado
 * @param maximoTentativas tentativas de cada mensagem quando a falha é passageira
 * @param novaTentativa espera antes de tentar de novo, multiplicada pelo número de tentativas
 */
@ConfigurationProperties("gf.alertas.whatsapp")
public record PropriedadesDoCanalWhatsapp(
        int limiteDiario, double avisoDoLimite, int maximoTentativas, Duration novaTentativa, Codigo codigo) {

    /**
     * @param validade quanto tempo o código vale
     * @param maximoTentativas erros aceitos por código
     * @param maximoPedidos códigos por usuário a cada 24 h
     */
    public record Codigo(Duration validade, int maximoTentativas, int maximoPedidos) {}

    public PropriedadesDoCanalWhatsapp {
        if (limiteDiario < 1 || maximoTentativas < 1 || avisoDoLimite <= 0 || avisoDoLimite > 1) {
            throw new IllegalArgumentException("limite, tentativas ou aviso do WhatsApp inválido");
        }
    }

    /** Quantidade a partir da qual o gestor é avisado. */
    public int avisarEm() {
        return (int) Math.ceil(limiteDiario * avisoDoLimite);
    }
}
