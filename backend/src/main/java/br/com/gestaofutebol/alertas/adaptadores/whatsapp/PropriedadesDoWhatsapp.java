package br.com.gestaofutebol.alertas.adaptadores.whatsapp;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Acesso ao provedor de WhatsApp (API oficial da Meta, ADR 0016). Sem os cinco segredos o canal fica
 * desligado. Nenhum deles vai para o repositório ou para log.
 *
 * @param url endereço da API com a versão
 * @param numeroId identificador do número do clube na Meta (não é o telefone)
 * @param token token de acesso permanente do aplicativo
 * @param segredoDoApp confere a assinatura dos retornos
 * @param tokenDeVerificacao combinado com a Meta no cadastro do webhook
 * @param chaveDosDados cifra os telefones no banco; trocar invalida os consentimentos gravados
 */
@ConfigurationProperties("gf.alertas.whatsapp.provedor")
public record PropriedadesDoWhatsapp(
        URI url,
        String numeroId,
        String token,
        String segredoDoApp,
        String tokenDeVerificacao,
        String chaveDosDados,
        Duration timeout) {

    static final int CHAVE_MINIMA = 32;

    public PropriedadesDoWhatsapp {
        url = url == null ? URI.create("https://graph.facebook.com/v27.0") : url;
        numeroId = limpar(numeroId);
        token = limpar(token);
        segredoDoApp = limpar(segredoDoApp);
        tokenDeVerificacao = limpar(tokenDeVerificacao);
        chaveDosDados = limpar(chaveDosDados);
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
        if (!numeroId.matches("\\d*")) {
            throw new IllegalArgumentException("WHATSAPP_NUMERO_ID deve ter só dígitos");
        }
        if (!chaveDosDados.isEmpty() && chaveDosDados.length() < CHAVE_MINIMA) {
            throw new IllegalArgumentException(
                    "WHATSAPP_CHAVE_DOS_DADOS precisa de ao menos " + CHAVE_MINIMA + " caracteres");
        }
    }

    public boolean completas() {
        return !numeroId.isEmpty()
                && !token.isEmpty()
                && !segredoDoApp.isEmpty()
                && !tokenDeVerificacao.isEmpty()
                && !chaveDosDados.isEmpty();
    }

    @Override
    public String toString() {
        return "PropriedadesDoWhatsapp[url=" + url + ", completas=" + completas() + "]";
    }

    private static String limpar(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
