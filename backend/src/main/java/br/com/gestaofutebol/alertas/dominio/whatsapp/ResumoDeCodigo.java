package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.util.UUID;

/** Porta: transforma o código de confirmação no resumo que fica gravado. */
public interface ResumoDeCodigo {

    String resumoDoCodigo(String codigo, UUID consentimentoId);
}
