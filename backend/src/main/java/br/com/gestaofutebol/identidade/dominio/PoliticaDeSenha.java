package br.com.gestaofutebol.identidade.dominio;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Regra das senhas novas: tamanho mínimo e recusa do que é óbvio. Sem exigir símbolo ou maiúscula, que
 * levam a senhas previsíveis. Senhas antigas continuam valendo até serem trocadas.
 */
public record PoliticaDeSenha(int tamanhoMinimo) {

    /** O bcrypt só considera 72 bytes. */
    public static final int MAXIMO_DE_BYTES = 72;

    private static final Set<String> COMUNS = Set.of(
            "1234567890",
            "12345678910",
            "123456789012",
            "0123456789",
            "0987654321",
            "qwertyuiop",
            "qwerty123456",
            "password123",
            "senha12345",
            "senha123456",
            "senhasenha",
            "minhasenha",
            "mudar12345",
            "futebol123",
            "futebol1234",
            "brasil1234");

    public PoliticaDeSenha {
        if (tamanhoMinimo < 8 || tamanhoMinimo > 64) {
            throw new IllegalArgumentException("o tamanho mínimo da senha deve ficar entre 8 e 64");
        }
    }

    /** @throws IllegalArgumentException com a mensagem para a pessoa, se a senha for recusada */
    public void conferir(String senha, String email) {
        if (senha == null || senha.codePointCount(0, senha.length()) < tamanhoMinimo) {
            throw new IllegalArgumentException("A senha precisa ter pelo menos " + tamanhoMinimo + " caracteres.");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_DE_BYTES) {
            throw new IllegalArgumentException("A senha é longa demais. Use até 72 caracteres.");
        }
        String minuscula = senha.strip().toLowerCase(Locale.ROOT);
        String usuarioDoEmail = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        boolean obvia = COMUNS.contains(minuscula)
                || minuscula.chars().distinct().count() < 4
                || minuscula.equals(email)
                || minuscula.equals(usuarioDoEmail);
        if (obvia) {
            throw new IllegalArgumentException("Essa senha é fácil de adivinhar. Escolha outra.");
        }
    }
}
