package br.com.gestaofutebol.compartilhado.aplicacao;

import java.util.Objects;

/**
 * Liga o nome estável de uma mensagem da fila à classe que a representa. Cada módulo declara os seus
 * como beans; só esses tipos são aceitos na leitura (o nome vai no cabeçalho {@code __TypeId__}, não o
 * nome da classe Java, porque o serviço de IA em Python lê as mesmas mensagens).
 */
public record TipoDeMensagem(String nome, Class<?> classe) {

    public TipoDeMensagem {
        Objects.requireNonNull(nome);
        Objects.requireNonNull(classe);
    }
}
