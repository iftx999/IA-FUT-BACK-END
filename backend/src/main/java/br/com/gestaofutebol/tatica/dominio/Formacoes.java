package br.com.gestaofutebol.tatica.dominio;

import java.util.List;
import java.util.Optional;

/** Formações disponíveis, lidas da configuração. */
public interface Formacoes {

    List<Formacao> todas();

    default Optional<Formacao> porCodigo(String codigo) {
        return todas().stream().filter(f -> f.codigo().equals(codigo)).findFirst();
    }
}
