package br.com.gestaofutebol.compartilhado.aplicacao;

/** Recurso inexistente ou de outro clube. As duas situações respondem igual, para não vazar IDs. */
public class RecursoNaoEncontradoException extends RuntimeException {

    /** @param recurso o nome ("Usuário"), ou a frase inteira, com ponto final ("Lesão não encontrada.") */
    public RecursoNaoEncontradoException(String recurso) {
        super(recurso.endsWith(".") ? recurso : recurso + " não encontrado.");
    }
}
