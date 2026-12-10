package br.com.gestaofutebol.identidade.adaptadores.seguranca;

import br.com.gestaofutebol.identidade.dominio.CodificadorDeSenha;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class CodificadorDeSenhaSpring implements CodificadorDeSenha {

    /** O bcrypt só considera 72 bytes; senhas maiores são recusadas na borda e aqui. */
    static final int LIMITE_BYTES = 72;

    private final PasswordEncoder codificador;
    private final String hashFicticio;

    CodificadorDeSenhaSpring(PasswordEncoder codificador) {
        this.codificador = codificador;
        this.hashFicticio = codificador.encode("senha-ficticia-para-tempo-constante");
    }

    @Override
    public String codificar(String senhaEmClaro) {
        if (excedeLimite(senhaEmClaro)) {
            throw new IllegalArgumentException("senha excede o tamanho máximo");
        }
        return codificador.encode(senhaEmClaro);
    }

    @Override
    public boolean confere(String senhaEmClaro, String hash) {
        if (senhaEmClaro == null || excedeLimite(senhaEmClaro)) {
            return false;
        }
        return codificador.matches(senhaEmClaro, hash);
    }

    @Override
    public void simularVerificacao(String senhaEmClaro) {
        String candidata = senhaEmClaro == null || excedeLimite(senhaEmClaro) ? "" : senhaEmClaro;
        codificador.matches(candidata, hashFicticio);
    }

    private static boolean excedeLimite(String senha) {
        return senha.getBytes(StandardCharsets.UTF_8).length > LIMITE_BYTES;
    }
}
