package br.com.gestaofutebol.identidade.dominio;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Usuário do sistema. Guarda só o hash da senha; o valor em claro nunca chega ao domínio. Quem foi
 * convidado e ainda não definiu a senha não está ativo: não entra nem recebe alerta.
 */
public record Usuario(
        UUID id,
        UUID clubeId,
        String nome,
        String email,
        String senhaHash,
        Perfil perfil,
        boolean ativo,
        boolean convitePendente,
        Instant senhaDefinidaEm) {

    public static final int TAMANHO_MAXIMO_NOME = 120;

    public Usuario {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(clubeId, "clubeId");
        Objects.requireNonNull(perfil, "perfil");
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("nome é obrigatório");
        }
        if (senhaHash == null || senhaHash.isBlank()) {
            throw new IllegalArgumentException("senhaHash é obrigatório");
        }
        email = normalizarEmail(email);
        if (email.isEmpty()) {
            throw new IllegalArgumentException("email é obrigatório");
        }
        if (ativo && convitePendente) {
            throw new IllegalArgumentException("convite pendente não pode estar ativo");
        }
        nome = nome.strip();
        if (nome.length() > TAMANHO_MAXIMO_NOME) {
            throw new IllegalArgumentException("nome deve ter no máximo " + TAMANHO_MAXIMO_NOME + " caracteres");
        }
    }

    public static Usuario novo(UUID clubeId, String nome, String email, String senhaHash, Perfil perfil) {
        return new Usuario(UUID.randomUUID(), clubeId, nome, email, senhaHash, perfil, true, false, Instant.now());
    }

    /** @param senhaInutilizavel hash de um valor aleatório que ninguém conhece */
    public static Usuario convidado(UUID clubeId, String nome, String email, String senhaInutilizavel, Perfil perfil) {
        return new Usuario(UUID.randomUUID(), clubeId, nome, email, senhaInutilizavel, perfil, false, true, null);
    }

    public SituacaoDoUsuario situacao() {
        if (ativo) {
            return SituacaoDoUsuario.ATIVO;
        }
        return convitePendente ? SituacaoDoUsuario.CONVIDADO : SituacaoDoUsuario.INATIVO;
    }

    public Usuario desativado() {
        return new Usuario(id, clubeId, nome, email, senhaHash, perfil, false, false, senhaDefinidaEm);
    }

    /** Volta a ativo; quem nunca definiu a senha volta a convidado e precisa de um link novo. */
    public Usuario reativado() {
        boolean temSenha = senhaDefinidaEm != null;
        return new Usuario(id, clubeId, nome, email, senhaHash, perfil, temSenha, !temSenha, senhaDefinidaEm);
    }

    public Usuario comDados(String novoNome, Perfil novoPerfil) {
        return new Usuario(
                id, clubeId, novoNome, email, senhaHash, novoPerfil, ativo, convitePendente, senhaDefinidaEm);
    }

    /** Senha nova. Para o convidado, também conclui o convite. */
    public Usuario comSenha(String novoHash, Instant agora) {
        return new Usuario(id, clubeId, nome, email, novoHash, perfil, ativo || convitePendente, false, agora);
    }

    public static String normalizarEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    /** Evita que o hash apareça em logs por acidente. */
    @Override
    public String toString() {
        return "Usuario[id=" + id + ", clubeId=" + clubeId + ", perfil=" + perfil + ", situacao=" + situacao() + "]";
    }
}
