package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import br.com.gestaofutebol.compartilhado.adaptadores.persistencia.ContextoDeClubeAtual;
import br.com.gestaofutebol.identidade.dominio.EmissorDeTokenAcesso;
import br.com.gestaofutebol.identidade.dominio.TokenAcesso;
import br.com.gestaofutebol.identidade.dominio.Usuario;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Emite o JWT de acesso. Carrega só o necessário: id do usuário (sub), perfil e clube. */
@Component
class EmissorJwt implements EmissorDeTokenAcesso {

    private final JwtEncoder codificador;
    private final PropriedadesSeguranca propriedades;

    EmissorJwt(JwtEncoder codificador, PropriedadesSeguranca propriedades) {
        this.codificador = codificador;
        this.propriedades = propriedades;
    }

    @Override
    public TokenAcesso emitir(Usuario usuario, boolean restrita, Instant agora) {
        Instant expiraEm = agora.plus(propriedades.duracaoAcesso());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(propriedades.jwt().emissor())
                .subject(usuario.id().toString())
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .claim(ContextoDeClubeAtual.CLAIM_CLUBE, usuario.clubeId().toString());
        if (!restrita) {
            claims.claim(ConfiguracaoSeguranca.CLAIM_PERFIL, usuario.perfil().name());
        }
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        String valor = codificador
                .encode(JwtEncoderParameters.from(cabecalho, claims.build()))
                .getTokenValue();
        return new TokenAcesso(valor, expiraEm);
    }
}
