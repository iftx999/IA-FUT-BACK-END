package br.com.gestaofutebol.tatica.dominio;

import java.util.List;

/** Desenho tático com os 11 espaços de titular. Vem de configuração, nunca do código (T009). */
public record Formacao(String codigo, String nome, List<Vaga> vagas) {

    public static final int TITULARES = 11;

    public Formacao {
        if (codigo == null || codigo.isBlank() || codigo.length() > 20) {
            throw new IllegalArgumentException("código da formação deve ter de 1 a 20 caracteres");
        }
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("formação " + codigo + " sem nome");
        }
        if (vagas == null || vagas.size() != TITULARES) {
            throw new IllegalArgumentException("formação " + codigo + " precisa de " + TITULARES + " vagas");
        }
        vagas = List.copyOf(vagas);
    }
}
