package br.com.gestaofutebol.ia.dominio;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Números escritos num texto, com vírgula ou ponto decimal tratados igual ("1,5" e "1.5"). A regra é a mesma do
 * serviço de IA ({@code ia_service.tarefas.texto.numeros}).
 */
public final class NumerosDoTexto {

    private static final Pattern NUMERO = Pattern.compile("\\d+(?:[.,]\\d+)?");

    private NumerosDoTexto() {}

    public static Set<String> de(String texto) {
        Set<String> encontrados = new HashSet<>();
        Matcher m = NUMERO.matcher(texto);
        while (m.find()) {
            encontrados.add(m.group().replace(',', '.'));
        }
        return encontrados;
    }
}
