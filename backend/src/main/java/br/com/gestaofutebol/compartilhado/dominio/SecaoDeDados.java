package br.com.gestaofutebol.compartilhado.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Um grupo de dados da cópia entregue ao atleta (T040), já escrito para leitura: quem recebe é uma pessoa,
 * não um sistema.
 *
 * @param finalidade para que o clube usa esses dados
 */
public record SecaoDeDados(String titulo, String finalidade, List<String> colunas, List<List<String>> linhas) {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MOMENTO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String SEM_VALOR = "—";

    public SecaoDeDados {
        colunas = List.copyOf(colunas);
        linhas = linhas.stream().map(List::copyOf).toList();
        for (List<String> linha : linhas) {
            if (linha.size() != colunas.size()) {
                throw new IllegalArgumentException("linha com número de colunas diferente em " + titulo);
            }
        }
    }

    public static String data(LocalDate data) {
        return data == null ? SEM_VALOR : DATA.format(data);
    }

    /** Dia e hora no horário de Brasília. */
    public static String momento(Instant momento) {
        return momento == null ? SEM_VALOR : MOMENTO.format(momento.atZone(FUSO));
    }

    public static String texto(Object valor) {
        return valor == null || valor.toString().isBlank() ? SEM_VALOR : valor.toString();
    }

    /** Código do sistema em texto corrido: LATERAL_DIREITO vira "Lateral direito". */
    public static String codigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return SEM_VALOR;
        }
        String frase = codigo.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(frase.charAt(0)) + frase.substring(1);
    }
}
