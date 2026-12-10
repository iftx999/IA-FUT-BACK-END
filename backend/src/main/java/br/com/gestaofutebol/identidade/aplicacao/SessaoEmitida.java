package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.TokenAcesso;
import java.time.Instant;

/** Resultado de login ou renovação: token de acesso e valor bruto do novo token de renovação. */
public record SessaoEmitida(
        Instant emitidaEm, TokenAcesso tokenAcesso, String tokenRenovacao, Instant renovacaoExpiraEm) {

    @Override
    public String toString() {
        return "SessaoEmitida[acessoExpiraEm=" + tokenAcesso.expiraEm() + "]";
    }
}
