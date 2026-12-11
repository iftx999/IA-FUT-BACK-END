package br.com.gestaofutebol.identidade.aplicacao;

import br.com.gestaofutebol.identidade.dominio.EmissorDeTokenAcesso;
import br.com.gestaofutebol.identidade.dominio.SegundosFatores;
import br.com.gestaofutebol.identidade.dominio.TokenRenovacao;
import br.com.gestaofutebol.identidade.dominio.TokensRenovacao;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Abre a sessão. Quem é obrigado a usar a verificação em duas etapas e ainda não ativou recebe um token sem
 * perfil, que só serve para ativar. Chame dentro de uma transação.
 */
@Component
public class EmissaoDeSessao {

    private final TokensRenovacao tokens;
    private final EmissorDeTokenAcesso emissor;
    private final PoliticaDeSessao politica;
    private final SegundosFatores fatores;
    private final PoliticaDoSegundoFator segundoFator;

    public EmissaoDeSessao(
            TokensRenovacao tokens,
            EmissorDeTokenAcesso emissor,
            PoliticaDeSessao politica,
            SegundosFatores fatores,
            PoliticaDoSegundoFator segundoFator) {
        this.tokens = tokens;
        this.emissor = emissor;
        this.politica = politica;
        this.fatores = fatores;
        this.segundoFator = segundoFator;
    }

    public SessaoEmitida emitir(Usuario usuario, Instant agora) {
        boolean restrita = segundoFator.obriga(usuario.perfil()) && !fatores.ativo(usuario.id());
        String valorBruto = TokenRenovacao.gerarValorBruto();
        TokenRenovacao renovacao =
                TokenRenovacao.novo(usuario.id(), valorBruto, agora.plus(politica.duracaoRenovacao()));
        tokens.salvar(renovacao);
        return new SessaoEmitida(agora, emissor.emitir(usuario, restrita, agora), valorBruto, renovacao.expiraEm());
    }
}
