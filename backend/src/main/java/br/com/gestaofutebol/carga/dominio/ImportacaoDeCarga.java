package br.com.gestaofutebol.carga.dominio;

import br.com.gestaofutebol.compartilhado.dominio.TextoDeBusca;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Lê a planilha de carga (CSV, modelo em docs/09-carga-de-treino.md) e separa as linhas válidas dos
 * erros, linha a linha. Uma linha errada não impede as outras.
 *
 * <p>Cabeçalho obrigatório com as colunas {@code atleta}, {@code data}, {@code minutos} e
 * {@code carga}; {@code sessao} e {@code pse} são opcionais. Separador {@code ;} (padrão do Excel em
 * português, aceita vírgula decimal) ou {@code ,}. Datas em {@code dd/mm/aaaa} ou
 * {@code aaaa-mm-dd}. O atleta é achado pelo nome, sem diferença de acento e maiúsculas.
 */
public final class ImportacaoDeCarga {

    public static final int MAXIMO_DE_LINHAS = 5_000;
    static final List<String> OBRIGATORIAS = List.of("atleta", "data", "minutos", "carga");

    private static final DateTimeFormatter BRASILEIRA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    /** Resultado da busca do atleta pelo nome da planilha. */
    public sealed interface Atleta permits Atleta.Encontrado, Atleta.NaoEncontrado, Atleta.Ambiguo {

        record Encontrado(UUID id) implements Atleta {}

        record NaoEncontrado() implements Atleta {}

        record Ambiguo() implements Atleta {}
    }

    public record LinhaValida(
            int linha, UUID atletaId, LocalDate data, int sessao, int minutos, BigDecimal carga, Integer pse) {}

    public record ErroDeLinha(int linha, String mensagem) {}

    public record Resultado(List<LinhaValida> validas, List<ErroDeLinha> erros) {

        public Resultado {
            validas = List.copyOf(validas);
            erros = List.copyOf(erros);
        }
    }

    private ImportacaoDeCarga() {}

    /**
     * @param atletaPorNome busca do atleta pelo nome já normalizado ({@link TextoDeBusca})
     */
    public static Resultado ler(String texto, Function<String, Atleta> atletaPorNome, LocalDate hoje) {
        List<String> linhas = texto.replace("﻿", "").lines().toList();
        int cabecalho = 0;
        while (cabecalho < linhas.size() && linhas.get(cabecalho).isBlank()) {
            cabecalho++;
        }
        if (cabecalho == linhas.size()) {
            return new Resultado(List.of(), List.of(new ErroDeLinha(1, "arquivo vazio")));
        }
        String primeira = linhas.get(cabecalho);
        char separador = primeira.indexOf(';') >= 0 ? ';' : ',';
        List<String> colunas = dividir(primeira, separador).stream()
                .map(TextoDeBusca::normalizar)
                .toList();
        List<String> faltando =
                OBRIGATORIAS.stream().filter(c -> !colunas.contains(c)).toList();
        if (!faltando.isEmpty()) {
            return new Resultado(
                    List.of(),
                    List.of(new ErroDeLinha(
                            cabecalho + 1, "cabeçalho sem a(s) coluna(s): " + String.join(", ", faltando))));
        }
        if (linhas.size() - cabecalho - 1 > MAXIMO_DE_LINHAS) {
            return new Resultado(
                    List.of(), List.of(new ErroDeLinha(1, "no máximo " + MAXIMO_DE_LINHAS + " linhas por arquivo")));
        }

        List<LinhaValida> validas = new ArrayList<>();
        List<ErroDeLinha> erros = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        for (int i = cabecalho + 1; i < linhas.size(); i++) {
            String bruta = linhas.get(i);
            if (bruta.isBlank()) {
                continue;
            }
            int numero = i + 1;
            try {
                Map<String, String> campos = campos(colunas, dividir(bruta, separador));
                LinhaValida linha = interpretar(numero, campos, separador, atletaPorNome, hoje);
                String chave = linha.atletaId() + "|" + linha.data() + "|" + linha.sessao();
                if (!vistas.add(chave)) {
                    throw new IllegalArgumentException("atleta, data e sessão repetidos em outra linha do arquivo");
                }
                validas.add(linha);
            } catch (IllegalArgumentException e) {
                erros.add(new ErroDeLinha(numero, e.getMessage()));
            }
        }
        return new Resultado(validas, erros);
    }

    private static LinhaValida interpretar(
            int numero, Map<String, String> c, char separador, Function<String, Atleta> atletaPorNome, LocalDate hoje) {
        String nome = c.getOrDefault("atleta", "");
        if (nome.isBlank()) {
            throw new IllegalArgumentException("atleta em branco");
        }
        UUID atletaId = switch (atletaPorNome.apply(TextoDeBusca.normalizar(nome))) {
            case Atleta.Encontrado e -> e.id();
            case Atleta.NaoEncontrado n ->
                throw new IllegalArgumentException("atleta \"" + nome.strip() + "\" não encontrado no elenco ativo");
            case Atleta.Ambiguo a ->
                throw new IllegalArgumentException("há mais de um atleta chamado \"" + nome.strip() + "\"");
        };
        LocalDate data = data(c.getOrDefault("data", ""));
        CargaTreino.validarData(data, hoje);
        int sessao = c.getOrDefault("sessao", "").isBlank() ? 1 : inteiro("sessao", c.get("sessao"));
        int minutos = inteiro("minutos", c.getOrDefault("minutos", ""));
        BigDecimal carga = decimal(c.getOrDefault("carga", ""), separador);
        Integer pse = c.getOrDefault("pse", "").isBlank() ? null : inteiro("pse", c.get("pse"));
        CargaTreino.validar(sessao, minutos, carga, pse);
        return new LinhaValida(numero, atletaId, data, sessao, minutos, carga, pse);
    }

    private static Map<String, String> campos(List<String> colunas, List<String> valores) {
        if (valores.size() > colunas.size()) {
            throw new IllegalArgumentException("mais valores que colunas no cabeçalho");
        }
        var mapa = new java.util.HashMap<String, String>();
        for (int i = 0; i < valores.size(); i++) {
            mapa.put(colunas.get(i), valores.get(i).strip());
        }
        return mapa;
    }

    private static LocalDate data(String texto) {
        if (texto.isBlank()) {
            throw new IllegalArgumentException("data em branco");
        }
        try {
            return texto.contains("/") ? LocalDate.parse(texto, BRASILEIRA) : LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("data inválida: \"" + texto + "\" (use dd/mm/aaaa)");
        }
    }

    private static int inteiro(String coluna, String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(coluna + " em branco");
        }
        try {
            return Integer.parseInt(texto.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(coluna + " não é um número inteiro: \"" + texto + "\"");
        }
    }

    private static BigDecimal decimal(String texto, char separador) {
        if (texto.isBlank()) {
            throw new IllegalArgumentException("carga em branco");
        }
        String normal = separador == ';' ? texto.replace(".", "").replace(',', '.') : texto;
        if (separador == ';' && !texto.contains(",") && texto.matches("\\d+\\.\\d{1,2}")) {
            // "412.5" com ponto decimal numa planilha com ';' também vale.
            normal = texto;
        }
        try {
            return new BigDecimal(normal.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("carga não é um número: \"" + texto + "\"");
        }
    }

    /** Divide respeitando aspas ("Silva; Jr." fica junto). */
    static List<String> dividir(String linha, char separador) {
        List<String> partes = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < linha.length(); i++) {
            char ch = linha.charAt(i);
            if (ch == '"') {
                if (entreAspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                    atual.append('"');
                    i++;
                } else {
                    entreAspas = !entreAspas;
                }
            } else if (ch == separador && !entreAspas) {
                partes.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(ch);
            }
        }
        partes.add(atual.toString());
        return partes;
    }
}
