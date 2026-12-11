package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.LimiteDeTentativas;
import br.com.gestaofutebol.identidade.dominio.TentativasDeAcesso;
import br.com.gestaofutebol.identidade.dominio.TentativasDeAcesso.Tipo;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Limites por e-mail digitado, exista ou não: a recusa por excesso não revela cadastro. Limite por
 * endereço de rede é do proxy reverso, que é quem conhece o endereço real (ADR 0017).
 */
@Component
public class ControleDeTentativas {

    private final TentativasDeAcesso tentativas;
    private final PoliticaDeAcesso politica;
    private final Clock relogio;

    public ControleDeTentativas(TentativasDeAcesso tentativas, PoliticaDeAcesso politica, Clock relogio) {
        this.tentativas = tentativas;
        this.politica = politica;
        this.relogio = relogio;
    }

    /** @throws MuitasTentativasException se o e-mail passou do limite de senhas erradas */
    public void conferirSenha(String email) {
        espera(Tipo.SENHA, email).ifPresent(falta -> {
            throw new MuitasTentativasException(falta);
        });
    }

    public void senhaErrada(String email) {
        tentativas.registrar(Tipo.SENHA, chave(email), relogio.instant());
    }

    public void senhaCerta(String email) {
        tentativas.esquecer(Tipo.SENHA, chave(email));
    }

    /** @throws MuitasTentativasException se passou do limite de códigos errados nas duas etapas */
    public void conferirCodigo(String email) {
        espera(Tipo.CODIGO, email).ifPresent(falta -> {
            throw new MuitasTentativasException(falta);
        });
    }

    public void codigoErrado(String email) {
        tentativas.registrar(Tipo.CODIGO, chave(email), relogio.instant());
    }

    public void codigoCerto(String email) {
        tentativas.esquecer(Tipo.CODIGO, chave(email));
    }

    /** Conta o pedido, se ainda couber. */
    public boolean cabeRecuperacao(String email) {
        if (espera(Tipo.RECUPERACAO, email).isPresent()) {
            return false;
        }
        tentativas.registrar(Tipo.RECUPERACAO, chave(email), relogio.instant());
        return true;
    }

    /** @throws MuitasTentativasException se já saíram convites demais para o e-mail */
    public void contarConvite(String email) {
        espera(Tipo.CONVITE, email).ifPresent(falta -> {
            throw new MuitasTentativasException(falta);
        });
        tentativas.registrar(Tipo.CONVITE, chave(email), relogio.instant());
    }

    private Optional<Duration> espera(Tipo tipo, String email) {
        LimiteDeTentativas limite = switch (tipo) {
            case SENHA -> politica.senha();
            case RECUPERACAO -> politica.recuperacao();
            case CONVITE -> politica.convite();
            case CODIGO -> politica.codigo();
        };
        Instant agora = relogio.instant();
        return limite.espera(
                tentativas.recentes(tipo, chave(email), agora.minus(limite.janela()), limite.maximo()), agora);
    }

    private static String chave(String email) {
        return TokenRenovacao.hashDe(Usuario.normalizarEmail(email));
    }
}
