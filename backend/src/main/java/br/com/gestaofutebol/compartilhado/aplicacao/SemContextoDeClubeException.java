package br.com.gestaofutebol.compartilhado.aplicacao;

public class SemContextoDeClubeException extends RuntimeException {

    public SemContextoDeClubeException() {
        super("Operação sem clube definido.");
    }
}
