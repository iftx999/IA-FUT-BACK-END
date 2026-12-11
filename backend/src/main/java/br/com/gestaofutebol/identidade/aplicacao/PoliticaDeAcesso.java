package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.LimiteDeTentativas;
import java.time.Duration;

/** Validade dos links e limites de tentativas, vindos da configuração. */
public record PoliticaDeAcesso(
        Duration validadeDoConvite,
        Duration validadeDaRecuperacao,
        LimiteDeTentativas senha,
        LimiteDeTentativas recuperacao,
        LimiteDeTentativas convite,
        LimiteDeTentativas codigo) {

    public PoliticaDeAcesso {
        exigirPositiva(validadeDoConvite, "validadeDoConvite");
        exigirPositiva(validadeDaRecuperacao, "validadeDaRecuperacao");
    }

    private static void exigirPositiva(Duration duracao, String nome) {
        if (duracao == null || duracao.isNegative() || duracao.isZero()) {
            throw new IllegalArgumentException(nome + " deve ser positiva");
        }
    }
}
