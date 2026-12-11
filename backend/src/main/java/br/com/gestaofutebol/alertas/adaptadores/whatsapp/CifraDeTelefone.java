package br.com.gestaofutebol.alertas.adaptadores.whatsapp;

import br.com.gestaofutebol.alertas.dominio.whatsapp.ResumoDeCodigo;
import br.com.gestaofutebol.alertas.dominio.whatsapp.Telefone;
import br.com.gestaofutebol.compartilhado.adaptadores.seguranca.Cifra;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Telefone cifrado no banco, preso ao id do consentimento, e o índice de busca. As chaves saem de
 * {@code WHATSAPP_CHAVE_DOS_DADOS}, uma para cada uso.
 */
@Component
public class CifraDeTelefone implements ResumoDeCodigo {

    private final Cifra cifra;

    public CifraDeTelefone(PropriedadesDoWhatsapp propriedades) {
        this.cifra = new Cifra(propriedades.chaveDosDados(), "whatsapp", "WHATSAPP_CHAVE_DOS_DADOS");
    }

    public byte[] cifrar(Telefone telefone, UUID consentimentoId) {
        return cifra.cifrar(telefone.numero(), consentimentoId);
    }

    public Telefone abrir(byte[] gravado, UUID consentimentoId) {
        return new Telefone(cifra.abrir(gravado, consentimentoId));
    }

    public String indice(Telefone telefone) {
        return cifra.resumo("indice", telefone.canonico());
    }

    @Override
    public String resumoDoCodigo(String codigo, UUID consentimentoId) {
        return cifra.resumo("codigo", consentimentoId + ":" + codigo);
    }
}
