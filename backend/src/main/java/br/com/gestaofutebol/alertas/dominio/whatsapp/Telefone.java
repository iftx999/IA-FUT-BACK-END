package br.com.gestaofutebol.alertas.dominio.whatsapp;

import java.util.Objects;

/**
 * Número de celular no formato E.164 sem o "+" (ex.: 5585999998888). Sem código do país, é brasileiro.
 * {@link #toString()} sai mascarado: o número inteiro nunca vai para log nem tela.
 */
public record Telefone(String numero) {

    private static final String BRASIL = "55";

    public Telefone {
        Objects.requireNonNull(numero);
        if (!numero.matches("[1-9]\\d{7,14}")) {
            throw new IllegalArgumentException("telefone inválido");
        }
    }

    /** @throws IllegalArgumentException sem repetir o que foi digitado (a mensagem vai para log e tela) */
    public static Telefone digitado(String texto) {
        String limpo = texto == null ? "" : texto.strip().replaceAll("[\\s().\\-]", "");
        boolean comPais = limpo.startsWith("+");
        String digitos = comPais ? limpo.substring(1) : limpo;
        if (!digitos.matches("\\d{8,15}")) {
            throw invalido();
        }
        if (!comPais) {
            digitos = digitos.length() == 13 && digitos.startsWith(BRASIL) ? digitos : BRASIL + digitos;
        }
        // Brasil: DDD e nono dígito, porque o WhatsApp do clube só fala com celular.
        if (digitos.startsWith(BRASIL) && !digitos.matches("55[1-9][1-9]9\\d{8}")) {
            throw invalido();
        }
        if (digitos.startsWith("0")) {
            throw invalido();
        }
        return new Telefone(digitos);
    }

    private static IllegalArgumentException invalido() {
        return new IllegalArgumentException(
                "informe um celular válido, com DDD (ex.: 85 99999-8888) ou com + e o código do país");
    }

    public String ultimosDigitos() {
        return numero.substring(numero.length() - 4);
    }

    /**
     * Forma única para comparar: o WhatsApp identifica parte dos celulares brasileiros sem o nono dígito
     * (contas antigas), então ele sai da comparação.
     */
    public String canonico() {
        return numero.matches("55\\d{2}9\\d{8}") ? numero.substring(0, 4) + numero.substring(5) : numero;
    }

    public static String mascarar(String ultimosDigitos) {
        return "•••• " + ultimosDigitos;
    }

    @Override
    public String toString() {
        return mascarar(ultimosDigitos());
    }
}
