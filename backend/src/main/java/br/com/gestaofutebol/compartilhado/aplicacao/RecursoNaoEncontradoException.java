package br.com.gestaofutebol.compartilhado.aplicacao;

/** Recurso inexistente ou de outro clube. As duas situações respondem igual, para não vazar IDs. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso) {
        super(recurso + " não encontrado.");
    }
}
