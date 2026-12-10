package br.com.gestaofutebol.identidade.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Token de renovação de sessão. É de uso único: ao renovar, o token usado é revogado e um novo é
 * emitido (rotação). Só o hash é persistido.
 */
public final class TokenRenovacao {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int BYTES_DO_VALOR = 32;

    private final UUID id;
    private final UUID usuarioId;
    private final String hash;
    private final Instant expiraEm;
    private Instant revogadoEm;

    public TokenRenovacao(UUID id, UUID usuarioId, String hash, Instant expiraEm, Instant revogadoEm) {
        this.id = Objects.requireNonNull(id, "id");
        this.usuarioId = Objects.requireNonNull(usuarioId, "usuarioId");
        this.hash = Objects.requireNonNull(hash, "hash");
        this.expiraEm = Objects.requireNonNull(expiraEm, "expiraEm");
        this.revogadoEm = revogadoEm;
    }

    public static TokenRenovacao novo(UUID usuarioId, String valorBruto, Instant expiraEm) {
        return new TokenRenovacao(UUID.randomUUID(), usuarioId, hashDe(valorBruto), expiraEm, null);
    }

    /** Gera um valor aleatório e imprevisível (256 bits), seguro para usar em URL e cookie. */
    public static String gerarValorBruto() {
        byte[] bytes = new byte[BYTES_DO_VALOR];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hashDe(String valorBruto) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(valorBruto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    public boolean revogado() {
        return revogadoEm != null;
    }

    public boolean expirado(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    public boolean utilizavel(Instant agora) {
        return !revogado() && !expirado(agora);
    }

    public void revogar(Instant agora) {
        if (revogadoEm == null) {
            revogadoEm = agora;
        }
    }

    public UUID id() {
        return id;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public String hash() {
        return hash;
    }

    public Instant expiraEm() {
        return expiraEm;
    }

    public Instant revogadoEm() {
        return revogadoEm;
    }
}
