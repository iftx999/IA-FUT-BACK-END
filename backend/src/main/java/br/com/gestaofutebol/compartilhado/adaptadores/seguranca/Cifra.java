package br.com.gestaofutebol.compartilhado.adaptadores.seguranca;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Cifra de dado no banco (AES-256-GCM, um vetor novo por gravação, preso ao id do dono) e resumos com chave
 * (HMAC). Cada uso tem a própria chave, derivada da chave da configuração.
 */
public final class Cifra {

    private static final int VETOR = 12;
    private static final int MARCA_EM_BITS = 128;

    private final SecureRandom sorteio = new SecureRandom();
    private final byte[] chave;
    private final String prefixo;
    private final String variavel;

    /**
     * @param assunto separa as chaves de cada módulo; mudar invalida o que já foi gravado
     * @param variavel nome da variável de ambiente, para a mensagem de erro
     */
    public Cifra(String chave, String assunto, String variavel) {
        this.chave = chave.getBytes(StandardCharsets.UTF_8);
        this.prefixo = "gestao-futebol:" + assunto + ":";
        this.variavel = variavel;
    }

    public byte[] cifrar(String texto, UUID dono) {
        byte[] vetor = new byte[VETOR];
        sorteio.nextBytes(vetor);
        byte[] cifrado = executar(Cipher.ENCRYPT_MODE, vetor, texto.getBytes(StandardCharsets.US_ASCII), dono);
        return ByteBuffer.allocate(VETOR + cifrado.length)
                .put(vetor)
                .put(cifrado)
                .array();
    }

    public String abrir(byte[] gravado, UUID dono) {
        ByteBuffer b = ByteBuffer.wrap(gravado);
        byte[] vetor = new byte[VETOR];
        b.get(vetor);
        byte[] cifrado = new byte[b.remaining()];
        b.get(cifrado);
        return new String(executar(Cipher.DECRYPT_MODE, vetor, cifrado, dono), StandardCharsets.US_ASCII);
    }

    /** Resumo que só quem tem a chave consegue refazer. */
    public String resumo(String uso, String texto) {
        return HexFormat.of().formatHex(hmac(derivar(uso), texto));
    }

    private byte[] executar(int modo, byte[] vetor, byte[] dados, UUID dono) {
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(modo, new SecretKeySpec(derivar("cifra"), "AES"), new GCMParameterSpec(MARCA_EM_BITS, vetor));
            cifra.updateAAD(dono.toString().getBytes(StandardCharsets.US_ASCII));
            return cifra.doFinal(dados);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("dado não pôde ser cifrado ou aberto (" + variavel + ")", e);
        }
    }

    private byte[] derivar(String uso) {
        if (chave.length == 0) {
            throw new IllegalStateException(variavel + " não configurada");
        }
        return hmac(chave, prefixo + uso);
    }

    private static byte[] hmac(byte[] chave, String texto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chave, "HmacSHA256"));
            return mac.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
