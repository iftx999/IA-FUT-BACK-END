package br.com.gestaofutebol.alertas.adaptadores.whatsapp;

import br.com.gestaofutebol.alertas.dominio.whatsapp.ResumoDeCodigo;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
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
import org.springframework.stereotype.Component;

/**
 * Telefone cifrado no banco (AES-256-GCM, um vetor novo por gravação, preso ao id do consentimento) e o
 * índice de busca (HMAC). As duas chaves saem de {@code WHATSAPP_CHAVE_DOS_DADOS}, uma para cada uso.
 */
@Component
public class CifraDeTelefone implements ResumoDeCodigo {

    private static final int VETOR = 12;
    private static final int MARCA_EM_BITS = 128;

    private final SecureRandom sorteio = new SecureRandom();
    private final byte[] chave;

    public CifraDeTelefone(PropriedadesDoWhatsapp propriedades) {
        this.chave = propriedades.chaveDosDados().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] cifrar(Telefone telefone, UUID consentimentoId) {
        byte[] vetor = new byte[VETOR];
        sorteio.nextBytes(vetor);
        byte[] cifrado = executar(
                Cipher.ENCRYPT_MODE, vetor, telefone.numero().getBytes(StandardCharsets.US_ASCII), consentimentoId);
        return ByteBuffer.allocate(VETOR + cifrado.length)
                .put(vetor)
                .put(cifrado)
                .array();
    }

    public Telefone abrir(byte[] gravado, UUID consentimentoId) {
        ByteBuffer b = ByteBuffer.wrap(gravado);
        byte[] vetor = new byte[VETOR];
        b.get(vetor);
        byte[] cifrado = new byte[b.remaining()];
        b.get(cifrado);
        return new Telefone(
                new String(executar(Cipher.DECRYPT_MODE, vetor, cifrado, consentimentoId), StandardCharsets.US_ASCII));
    }

    public String indice(Telefone telefone) {
        return HexFormat.of().formatHex(hmac(derivar("indice"), telefone.canonico()));
    }

    @Override
    public String resumoDoCodigo(String codigo, UUID consentimentoId) {
        return HexFormat.of().formatHex(hmac(derivar("codigo"), consentimentoId + ":" + codigo));
    }

    private byte[] executar(int modo, byte[] vetor, byte[] dados, UUID consentimentoId) {
        try {
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(modo, new SecretKeySpec(derivar("cifra"), "AES"), new GCMParameterSpec(MARCA_EM_BITS, vetor));
            cifra.updateAAD(consentimentoId.toString().getBytes(StandardCharsets.US_ASCII));
            return cifra.doFinal(dados);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("telefone não pôde ser cifrado ou aberto (WHATSAPP_CHAVE_DOS_DADOS)", e);
        }
    }

    private byte[] derivar(String uso) {
        if (chave.length == 0) {
            throw new IllegalStateException("WHATSAPP_CHAVE_DOS_DADOS não configurada");
        }
        return hmac(chave, "gestao-futebol:whatsapp:" + uso);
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
