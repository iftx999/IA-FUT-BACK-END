package br.com.gestaofutebol.identidade.dominio;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Usuário do sistema. Guarda só o hash da senha; o valor em claro nunca chega ao domínio. */
public record Usuario(
        UUID id, UUID clubeId, String nome, String email, String senhaHash, Perfil perfil, boolean ativo) {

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
        nome = nome.strip();
    }

    public static Usuario novo(UUID clubeId, String nome, String email, String senhaHash, Perfil perfil) {
        return new Usuario(UUID.randomUUID(), clubeId, nome, email, senhaHash, perfil, true);
    }

    public Usuario desativado() {
        return new Usuario(id, clubeId, nome, email, senhaHash, perfil, false);
    }

    public static String normalizarEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    /** Evita que o hash apareça em logs por acidente. */
    @Override
    public String toString() {
        return "Usuario[id=" + id + ", clubeId=" + clubeId + ", perfil=" + perfil + ", ativo=" + ativo + "]";
    }
}
