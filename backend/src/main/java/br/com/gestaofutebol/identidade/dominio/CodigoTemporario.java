package br.com.gestaofutebol.identidade.dominio;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Código de 6 números que muda a cada 30 segundos (RFC 6238, HMAC-SHA1), o formato que todo aplicativo
 * autenticador entende. O segredo vai em Base32, como no QR code.
 */
public final class CodigoTemporario {

    public static final int SEGUNDOS = 30;

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int BYTES_DO_SEGREDO = 20;
    private static final SecureRandom SORTEIO = new SecureRandom();

    private CodigoTemporario() {}

    public static String novoSegredo() {
        byte[] bytes = new byte[BYTES_DO_SEGREDO];
        SORTEIO.nextBytes(bytes);
        return base32(bytes);
    }

    /**
     * Intervalo em que o código vale: o atual, o anterior ou o próximo, para relógio um pouco errado. Vazio se
     * não confere. Quem chama recusa intervalo já usado.
     */
    public static OptionalLong passoDe(String segredo, String codigo, Instant agora) {
        long atual = agora.getEpochSecond() / SEGUNDOS;
        OptionalLong achado = OptionalLong.empty();
        for (long passo = atual - 1; passo <= atual + 1; passo++) {
            boolean confere = MessageDigest.isEqual(
                    codigo(segredo, passo).getBytes(StandardCharsets.US_ASCII),
                    codigo.getBytes(StandardCharsets.UTF_8));
            if (confere) {
                achado = OptionalLong.of(passo);
            }
        }
        return achado;
    }

    public static String codigo(String segredo, long passo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(deBase32(segredo), "HmacSHA1"));
            byte[] resumo =
                    mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(passo).array());
            int inicio = resumo[resumo.length - 1] & 0x0f;
            int numero = ByteBuffer.wrap(resumo, inicio, Integer.BYTES).getInt() & 0x7fffffff;
            return "%06d".formatted(numero % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA1 indisponível", e);
        }
    }

    static String base32(byte[] bytes) {
        StringBuilder texto = new StringBuilder();
        int acumulado = 0;
        int bits = 0;
        for (byte b : bytes) {
            acumulado = (acumulado << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                texto.append(BASE32.charAt((acumulado >> bits) & 31));
            }
            acumulado &= (1 << bits) - 1;
        }
        if (bits > 0) {
            texto.append(BASE32.charAt((acumulado << (5 - bits)) & 31));
        }
        return texto.toString();
    }

    private static byte[] deBase32(String texto) {
        ByteBuffer bytes = ByteBuffer.allocate(texto.length() * 5 / 8);
        int acumulado = 0;
        int bits = 0;
        for (char letra : texto.toCharArray()) {
            int valor = BASE32.indexOf(letra);
            if (valor < 0) {
                throw new IllegalArgumentException("segredo fora do formato Base32");
            }
            acumulado = (acumulado << 5) | valor;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                bytes.put((byte) (acumulado >> bits));
                acumulado &= (1 << bits) - 1;
            }
        }
        return bytes.array();
    }
}
