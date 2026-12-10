package br.com.gestaofutebol.compartilhado.dominio;

import java.text.Normalizer;
import java.util.Locale;

/** Normalização de textos para busca e unicidade: "São  Paulo" e "sao paulo" se encontram. */
public final class TextoDeBusca {

    private TextoDeBusca() {}

    /** Minúsculas, sem acentos e com espaços simples. Nulo vira texto vazio. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return semAcento.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
