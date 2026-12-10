package br.com.gestaofutebol.clube.dominio;

final class Textos {

    private Textos() {}

    static String obrigatorio(String valor, String campo, int tamanhoMaximo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }
        String limpo = valor.strip();
        if (limpo.length() > tamanhoMaximo) {
            throw new IllegalArgumentException(campo + " deve ter no máximo " + tamanhoMaximo + " caracteres");
        }
        return limpo;
    }
}
