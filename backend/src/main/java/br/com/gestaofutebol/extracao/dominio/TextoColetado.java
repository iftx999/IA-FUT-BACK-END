package br.com.gestaofutebol.extracao.dominio;

import java.time.Instant;
import java.util.UUID;

/** Texto pendente de extração (o conteúdo só existe enquanto está pendente). */
public record TextoColetado(
        UUID id,
        UUID clubeId,
        UUID fonteId,
        UUID coletaId,
        String chave,
        String url,
        String titulo,
        String texto,
        Instant publicadoEm,
        int tentativas) {

    /** O que vai para a IA: título e corpo. */
    public String paraExtrair() {
        if (texto == null || texto.isBlank()) {
            return titulo;
        }
        return titulo.isBlank() ? texto : titulo + "\n\n" + texto;
    }
}
